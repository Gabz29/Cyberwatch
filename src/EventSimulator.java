import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.SwingUtilities;

// Tâche de simulation : fabrique de faux événements, un par un, dans un thread à part.
// Runnable = "un morceau de code (la méthode run) que l'on confie à un Thread".
public class EventSimulator implements Runnable {

    // =====================================================
    // ======= Types et valeurs possibles des événements ===
    // =====================================================
    private static final int PAUSE_MS = 1000; // pause entre deux événements (en millisecondes)
    private static final String[] USERS = {"admin", "marie.curie", "paul.martin", "sophie.durand", "lucas.bernard"};
    // Attention : ces textes doivent être identiques à ceux testés dans SuspiciousActivity.getRiskScore()
    private static final String[] ACTIVITES = {"Scan de ports", "Téléchargements massif", "Modification de mot de passe"};
    // Début d'adresses IP fictives (203.0.113.x est une plage réservée aux exemples)
    private static final String[] RESEAUX = {"192.168.1.", "10.0.0.", "172.16.0.", "203.0.113."};
    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // Compteur d'identifiants partagé par toutes les simulations : relancer une simulation ne recrée pas d'Id déjà utilisé.
    // (Les événements écrits à la main dans Main vont de 101 à 303.)
    private static final AtomicInteger compteurId = new AtomicInteger(1000);

    private SecurityManager manager;
    private DatabaseManager database;
    private Runnable apresAjout; // code à exécuter après chaque ajout (ici : refresh() de la fenêtre)
    private Random random = new Random();
    // volatile : cette variable est modifiée par le thread graphique (stop) et lue par le thread de simulation
    private volatile boolean running = true;

    public EventSimulator(SecurityManager manager, DatabaseManager database, Runnable apresAjout){
        this.manager = manager;
        this.database = database;
        this.apresAjout = apresAjout;
    }

    // Garantit que les prochains Id dépassent maxId (par exemple les Id déjà relus depuis la base)
    public static void reserveIdsAfter(int maxId){
        compteurId.accumulateAndGet(maxId + 1, Math::max);
    }

    // Demande l'arrêt : la boucle de run() se termine à son prochain tour
    public void stop(){
        this.running = false;
    }

    @Override
    public void run(){
        while(this.running){
            SecurityEvent evenement = this.generateEvent();

            // Enregistrement dans MySQL : fait ICI, dans le thread de simulation,
            // pour que la fenêtre n'attende jamais la base de données.
            boolean enregistre = this.database.saveEvent(evenement);

            // Ajout en mémoire et affichage : on demande au thread graphique de le faire (règle Swing)
            SwingUtilities.invokeLater(() -> {
                this.manager.saveEvent(evenement);
                System.out.println("[Simulation] " + evenement + " | Score : " + evenement.getRiskScore()
                        + " | MySQL : " + (enregistre ? "enregistré" : "non enregistré"));
                this.apresAjout.run();
            });

            this.pause();
        }
    }

    // Pause découpée en petits morceaux de 0,1 s : un arrêt demandé est pris en compte très vite,
    // sans interrompre le thread (on ne risque donc pas de couper une requête MySQL en cours).
    private void pause(){
        try{
            for(int i = 0; i < PAUSE_MS / 100 && this.running; i++){
                Thread.sleep(100);
            }
        }
        catch(InterruptedException ex){
            this.running = false;
        }
    }

    // Fabrique un événement au hasard (un des 3 types, avec des valeurs aléatoires)
    private SecurityEvent generateEvent(){
        int id = compteurId.getAndIncrement();
        String ip = RESEAUX[this.random.nextInt(RESEAUX.length)] + (1 + this.random.nextInt(254));
        String date = LocalDateTime.now().format(FORMAT_DATE);

        int type = this.random.nextInt(3);
        if(type == 0){
            int nbFailure = 1 + this.random.nextInt(12); // de 1 à 12 échecs
            return new LoginFailure(nbFailure, id, ip, date);
        }
        else if(type == 1){
            String username = USERS[this.random.nextInt(USERS.length)];
            boolean outsideWorkingHours = this.random.nextBoolean();
            boolean isNewDevice = this.random.nextBoolean();
            return new LoginSuccess(username, outsideWorkingHours, isNewDevice, id, ip, date);
        }
        else{
            String activityType = ACTIVITES[this.random.nextInt(ACTIVITES.length)];
            int severityLevel = 1 + this.random.nextInt(5);      // de 1 à 5
            int dataVolumeMo = 100 + this.random.nextInt(80000); // de 100 à 80 099 Mo
            return new SuspiciousActivity(activityType, severityLevel, dataVolumeMo, id, ip, date);
        }
    }
}