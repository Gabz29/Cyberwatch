import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public class Main {
    public static void main(String[] args) {
        // ==================================================================
        // ======== PARTIE 3. Gestion des évènements et statistiques ========
        // ==================================================================
        SecurityManager manager = new SecurityManager();

        // ==================================================================
        // ======== PARTIE 6. Base de données MySQL =========================
        // ==================================================================
        DatabaseManager database = new DatabaseManager();
        chargerEvenements(manager, database);

        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        // Swing doit être utilisé depuis le thread graphique : on lui confie la création de la fenêtre
        SwingUtilities.invokeLater(() -> new CyberWatchWindow(manager, database));
    }

    // Remplit le gestionnaire : historique relu depuis MySQL, ou événements d'exemple
    private static void chargerEvenements(SecurityManager manager, DatabaseManager database){
        if(database.testConnection()){
            // La base répond : on relit l'historique déjà enregistré
            for(SecurityEvent e : database.loadEvents()){
                manager.saveEvent(e);
            }
            if(manager.getTotalEvent() == 0){
                // Base vide (première utilisation) : on y enregistre les événements d'exemple
                for(SecurityEvent e : creerExemples()){
                    database.saveEvent(e);
                    manager.saveEvent(e);
                }
            }
        }
        else{
            // Pas de base : l'application fonctionne quand même, mais rien n'est conservé
            System.out.println("Mode sans base de données : les événements ne seront pas conservés.");
            for(SecurityEvent e : creerExemples()){
                manager.saveEvent(e);
            }
        }
    }

    // Les événements d'exemple (écrits à la main)
    private static List<SecurityEvent> creerExemples(){
        List<SecurityEvent> exemples = new ArrayList<>();

        exemples.add(new LoginFailure(2, 101, "192.168.1.45", "2026-11-11 08:14"));
        exemples.add(new LoginFailure(8, 102, "192.168.1.99", "2026-11-11 11:32"));
        exemples.add(new LoginFailure(15, 103, "10.0.0.5", "2026-11-11 14:05"));

        exemples.add(new SuspiciousActivity("Scan de ports", 3, 4000, 201, "172.16.0.4", "2026-11-11 09:20"));
        exemples.add(new SuspiciousActivity("Téléchargements massif", 4, 50000, 202, "10.0.0.12", "2026-11-11 15:45"));
        exemples.add(new SuspiciousActivity("Modification de mot de passe", 5, 6548, 203, "192.168.1.150", "2026-11-11 16:10"));

        exemples.add(new LoginSuccess("marie.curie", false, false, 301, "192.168.1.20", "2026-11-11 08:05"));
        exemples.add(new LoginSuccess("admin", true, true, 302, "82.124.55.12", "2026-11-11 03:15"));
        exemples.add(new LoginSuccess("paul.martin", false, true, 303, "192.168.1.88", "2026-11-11 10:45"));

        return exemples;
    }
/*
    // Méthode pour transformer une liste de String en Integer
    public static int[] stringToInteger(String[] args){
        int[] values = new int[args.length];
        for(int i = 0; i < args.length; i++){
            values[i] = Integer.parseInt(args[i]);
        }
        return values;
    }

    // Méthode pour récupérer le min et le max d'une liste
    public static int[] paramValues(int[] values){
        int minValues = values[0];
        int maxValues = values[0];
        int [] param = new int[2];
        // On récupère le minimum et le maximum pour lequel il y a des valeurs
        for(int i = 0; i < values.length; i++){
            if(minValues > values[i]){
                minValues = values[i];
            }
            if(maxValues < values[i]){
                maxValues = values[i];
            }
        }
        // On conserve les paramètres dans une liste
        param[0] = minValues;
        param[1] = maxValues;

        return param;
    }
        */
}