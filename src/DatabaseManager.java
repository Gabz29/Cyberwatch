import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

// Tout ce qui parle à MySQL est ici (JDBC). Les autres classes ne connaissent ni SQL ni Connection.
// Chaque méthode ouvre sa propre connexion et la referme toute seule (try-with-resources).
// Aucune méthode ne lève d'exception vers l'extérieur : en cas de problème, la méthode affiche
// un message, renvoie false (ou une liste vide) et la base est considérée comme indisponible.
public class DatabaseManager {

    private static final String FICHIER_CONFIG = "db.properties";

    // Requêtes paramétrées : les valeurs passent par les "?", jamais par concaténation de texte
    private static final String SQL_INSERT = "INSERT INTO security_event "
            + "(id, event_type, ip_address, event_date, risk_score, nb_failure, username, "
            + "outside_working_hours, is_new_device, activity_type, severity_level, data_volume_mo) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String SQL_SELECT = "SELECT id, event_type, ip_address, event_date, nb_failure, username, "
            + "outside_working_hours, is_new_device, activity_type, severity_level, data_volume_mo "
            + "FROM security_event ORDER BY id";
    private static final String SQL_DELETE = "DELETE FROM security_event";

    private String url;
    private String user;
    private String password;
    // volatile : lu par le thread de simulation, modifié par d'autres threads
    private volatile boolean available = false;

    // Lit l'adresse, l'identifiant et le mot de passe dans db.properties
    public DatabaseManager(){
        Properties config = new Properties();
        try(Reader reader = Files.newBufferedReader(Paths.get(FICHIER_CONFIG), StandardCharsets.UTF_8)){
            config.load(reader);
            this.url = config.getProperty("db.url");
            this.user = config.getProperty("db.user");
            this.password = config.getProperty("db.password");
        }
        catch(IOException | IllegalArgumentException ex){
            System.out.println("[BD] Fichier " + FICHIER_CONFIG + " introuvable ou illisible : copie db.properties.example en db.properties.");
        }
    }

    // true si la base répond ET si on a le droit de l'utiliser
    public boolean isAvailable(){
        return this.available;
    }

    private Connection openConnection() throws SQLException {
        return DriverManager.getConnection(this.url, this.user, this.password);
    }

    // Vérifie que l'application peut se connecter à la base
    public boolean testConnection(){
        if(this.url == null){
            this.available = false;
            return false;
        }
        try(Connection connection = this.openConnection()){
            boolean valide = connection.isValid(2);
            this.available = valide;
            System.out.println("[BD] Connexion à la base réussie.");
            return valide;
        }
        catch(SQLException ex){
            this.handleError("connexion à la base", ex);
            return false;
        }
    }

    // Enregistre un événement. Renvoie true si l'enregistrement a réussi.
    public boolean saveEvent(SecurityEvent event){
        if(!this.available){
            return false;
        }
        try(Connection connection = this.openConnection();
            PreparedStatement statement = connection.prepareStatement(SQL_INSERT)){

            // Colonnes communes à tous les événements
            statement.setInt(1, event.getId());
            statement.setString(2, event.getClass().getSimpleName());
            statement.setString(3, event.getIpAddress());
            statement.setString(4, event.getDate());
            statement.setInt(5, event.getRiskScore());

            // Colonnes propres à un type : NULL par défaut, puis remplies selon le vrai type de l'événement
            statement.setNull(6, Types.INTEGER);
            statement.setNull(7, Types.VARCHAR);
            statement.setNull(8, Types.BOOLEAN);
            statement.setNull(9, Types.BOOLEAN);
            statement.setNull(10, Types.VARCHAR);
            statement.setNull(11, Types.INTEGER);
            statement.setNull(12, Types.INTEGER);

            if(event instanceof LoginFailure){
                LoginFailure failure = (LoginFailure) event;
                statement.setInt(6, failure.getNbFailure());
            }
            else if(event instanceof LoginSuccess){
                LoginSuccess success = (LoginSuccess) event;
                statement.setString(7, success.getUsername());
                statement.setBoolean(8, success.getOutsideWorkingHours());
                statement.setBoolean(9, success.getIsNewDevice());
            }
            else if(event instanceof SuspiciousActivity){
                SuspiciousActivity activity = (SuspiciousActivity) event;
                statement.setString(10, activity.getActivityType());
                statement.setInt(11, activity.getSeverityLevel());
                statement.setInt(12, activity.getDataVolumeMo());
            }

            statement.executeUpdate();
            return true;
        }
        catch(SQLException ex){
            this.handleError("enregistrement de l'événement " + event.getId(), ex);
            return false;
        }
    }

    // Relit tous les événements enregistrés, du plus ancien au plus récent.
    // Renvoie une liste vide si la table est vide (ou si la base est indisponible).
    public List<SecurityEvent> loadEvents(){
        List<SecurityEvent> events = new ArrayList<>();
        if(!this.available){
            return events;
        }
        try(Connection connection = this.openConnection();
            PreparedStatement statement = connection.prepareStatement(SQL_SELECT);
            ResultSet result = statement.executeQuery()){

            while(result.next()){
                int id = result.getInt("id");
                String type = result.getString("event_type");
                String ip = result.getString("ip_address");
                String date = result.getString("event_date");

                // On reconstruit l'objet Java du bon type. Le score n'est pas relu : il est recalculé par l'objet.
                if(type.equals("LoginFailure")){
                    events.add(new LoginFailure(result.getInt("nb_failure"), id, ip, date));
                }
                else if(type.equals("LoginSuccess")){
                    events.add(new LoginSuccess(result.getString("username"),
                            result.getBoolean("outside_working_hours"),
                            result.getBoolean("is_new_device"), id, ip, date));
                }
                else if(type.equals("SuspiciousActivity")){
                    events.add(new SuspiciousActivity(result.getString("activity_type"),
                            result.getInt("severity_level"),
                            result.getInt("data_volume_mo"), id, ip, date));
                }
                else{
                    System.out.println("[BD] Événement " + id + " ignoré : type inconnu (" + type + ").");
                }
            }
            System.out.println("[BD] " + events.size() + " événement(s) relu(s) depuis la base.");
        }
        catch(SQLException ex){
            this.handleError("lecture de l'historique", ex);
            events.clear();
        }
        return events;
    }

    // Supprime tous les événements enregistrés (bouton Réinitialiser)
    public boolean clearEvents(){
        if(!this.available){
            return false;
        }
        try(Connection connection = this.openConnection();
            PreparedStatement statement = connection.prepareStatement(SQL_DELETE)){
            statement.executeUpdate();
            return true;
        }
        catch(SQLException ex){
            this.handleError("suppression des événements", ex);
            return false;
        }
    }

    // Affiche un message clair, et passe la base en "indisponible" sauf pour une simple erreur de données
    private void handleError(String action, SQLException ex){
        String message = ex.getMessage() == null ? "" : ex.getMessage();
        System.out.println("[BD] Échec : " + action + ".");

        String sqlState = ex.getSQLState();
        if(sqlState != null && sqlState.startsWith("23")){
            // Violation de contrainte (par exemple Id déjà présent) : la connexion, elle, fonctionne
            System.out.println("     Valeur refusée par la base (Id déjà présent ?) : " + message);
            return;
        }

        if(message.contains("No suitable driver")){
            System.out.println("     Pilote JDBC MySQL introuvable : place le fichier .jar dans le dossier lib/ et lance avec -cp.");
        }
        else if(ex.getErrorCode() == 1045){
            System.out.println("     Identifiant ou mot de passe refusé : vérifie db.user et db.password.");
        }
        else if(ex.getErrorCode() == 1049){
            System.out.println("     Base inconnue : exécute d'abord le script schema.sql.");
        }
        else if(ex.getErrorCode() == 1146){
            System.out.println("     Table absente : exécute d'abord le script schema.sql.");
        }
        else if(sqlState != null && sqlState.startsWith("08")){
            System.out.println("     Connexion impossible : MySQL est-il démarré ? Vérifie l'adresse et le port dans db.url.");
        }
        System.out.println("     Détail : " + message);

        this.available = false;
        System.out.println("     Les événements ne seront plus enregistrés (redémarre l'application pour réessayer).");
    }
}
