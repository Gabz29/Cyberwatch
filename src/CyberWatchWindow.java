import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumnModel;

public class CyberWatchWindow extends JFrame implements ActionListener {

    private EventTableModel tableModel;

    private SecurityManager manager;
    private DatabaseManager database;

    // Partie haute : les 5 statistiques
    private JLabel labelTotal;
    private JLabel labelEchecs;
    private JLabel labelSuspectes;
    private JLabel labelCritiques;
    private JLabel labelMinMax;

    // Partie centre : le tableau et les 10 barres du graphique (une par score, de 0 à 9)
    private JTable tableEvents;
    private JProgressBar[] barres;

    // Partie basse : les boutons
    private JButton boutonAnalyse;
    private JButton boutonActualiser;
    private JButton boutonReinitialiser;

    // Simulation : null tant qu'elle n'est pas lancée (et de nouveau null après l'arrêt)
    private EventSimulator simulateur;
    private Thread threadSimulation;

    public CyberWatchWindow(SecurityManager manager, DatabaseManager database) {
        super("CyberWatch");
        this.manager = manager;
        this.database = database;

        this.setExtendedState(JFrame.MAXIMIZED_BOTH);
        this.setLayout(new BorderLayout(12, 12));
        ((JPanel) this.getContentPane()).setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        this.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        this.setLocationRelativeTo(null);

        // =============================
        // ======= PARTIE HAUTE ========
        // =============================
        JPanel panelStats = new JPanel(new GridLayout(1, 5, 12, 0));
        this.labelTotal = this.creerCarteStat(panelStats, "Total événements", new Color(13, 110, 253));
        this.labelEchecs = this.creerCarteStat(panelStats, "Échecs de connexion", new Color(255, 193, 7));
        this.labelSuspectes = this.creerCarteStat(panelStats, "Activités suspectes", new Color(111, 66, 193));
        this.labelCritiques = this.creerCarteStat(panelStats, "Événements critiques", new Color(220, 53, 69));
        this.labelMinMax = this.creerCarteStat(panelStats, "Score Min / Max", new Color(25, 135, 84));
        this.add(panelStats, BorderLayout.NORTH);

        // =============================
        // ======= PARTIE CENTRE =======
        // =============================
        // 1. AFFICHAGE DU JOURNAL D'EVENEMENTS
        this.tableModel = new EventTableModel();
        this.tableEvents = new JTable(this.tableModel) {
            @Override
            public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
                Component c = super.prepareRenderer(renderer, row, column);
                if (c instanceof JComponent) {
                    Object valeur = getValueAt(row, column);
                    ((JComponent) c).setToolTipText(valeur != null ? valeur.toString() : null);
                }
                return c;
            }
        };
        this.tableEvents.setRowHeight(30);
        this.tableEvents.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        this.tableEvents.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
        this.tableEvents.setShowVerticalLines(false);
        this.tableEvents.setGridColor(new Color(230, 233, 237));
        this.tableEvents.setIntercellSpacing(new Dimension(10, 1));
        this.tableEvents.setAutoCreateRowSorter(true);
        this.configurerColonnes();
        JScrollPane scrollPane = new JScrollPane(this.tableEvents);

        // 2. AFFICHAGE DU GRAPHIQUE DE REPARTITION DES SCORES
        JPanel grapheEvents = new JPanel(new GridLayout(10, 1, 0, 5));
        grapheEvents.setBorder(BorderFactory.createTitledBorder("Répartition des scores de risque (0 à 9)"));
        grapheEvents.setPreferredSize(new Dimension(400, 0));

        this.barres = new JProgressBar[10];
        for (int score = 0; score < this.barres.length; score++) {
            JPanel ligneScore = new JPanel(new BorderLayout(5, 0));

            JLabel labelScore = new JLabel("Score " + score + " :");
            labelScore.setPreferredSize(new Dimension(65, 20));

            this.barres[score] = new JProgressBar(0, 1);
            this.barres[score].setStringPainted(true);

            if (score >= 7) {
                this.barres[score].setForeground(new Color(220, 53, 69)); // Rouge
            } else if (score >= 4) {
                this.barres[score].setForeground(new Color(255, 193, 7)); // Orange
            } else {
                this.barres[score].setForeground(new Color(40, 167, 69)); // Vert
            }

            ligneScore.add(labelScore, BorderLayout.WEST);
            ligneScore.add(this.barres[score], BorderLayout.CENTER);

            grapheEvents.add(ligneScore);
        }

        // 3. PANEL PRINCIPAL
        JPanel panelEvents = new JPanel(new BorderLayout(12, 0));
        panelEvents.add(scrollPane, BorderLayout.CENTER);
        panelEvents.add(grapheEvents, BorderLayout.EAST);

        this.add(panelEvents, BorderLayout.CENTER);

        // =============================
        // ======= PARTIE BASSE ========
        // =============================
        JPanel panelActions = new JPanel(new GridLayout(1, 3, 12, 0));

        this.boutonAnalyse = this.creerBouton("Lancer l'analyse");
        panelActions.add(this.boutonAnalyse);

        this.boutonActualiser = this.creerBouton("Actualiser");
        panelActions.add(this.boutonActualiser);

        this.boutonReinitialiser = this.creerBouton("Réinitialiser");
        panelActions.add(this.boutonReinitialiser);

        this.add(panelActions, BorderLayout.SOUTH);

        // On remplit une première fois statistiques, tableau et graphique
        this.refresh();

        // Toujours à la fin du constructeur
        this.setVisible(true);
    }

    private JButton creerBouton(String texte) {
        JButton bouton = new JButton(texte);
        bouton.setFont(new Font("Segoe UI", Font.BOLD, 13));
        bouton.setPreferredSize(new Dimension(0, 38));
        bouton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        bouton.setFocusPainted(false);
        bouton.addActionListener(this);
        return bouton;
    }

    private void configurerColonnes() {
        TableColumnModel colonnes = this.tableEvents.getColumnModel();

        colonnes.getColumn(0).setPreferredWidth(55);   // Id
        colonnes.getColumn(0).setMaxWidth(80);

        colonnes.getColumn(1).setPreferredWidth(145);  // Date/Heure
        colonnes.getColumn(1).setMaxWidth(175);

        colonnes.getColumn(2).setPreferredWidth(140);  // Type d'événement
        colonnes.getColumn(2).setMaxWidth(180);

        colonnes.getColumn(3).setPreferredWidth(120);  // Adresse IP
        colonnes.getColumn(3).setMaxWidth(150);

        colonnes.getColumn(4).setPreferredWidth(105);  // Score de Risque
        colonnes.getColumn(4).setMaxWidth(130);

        colonnes.getColumn(5).setPreferredWidth(450);  // Détails spécifiques

        DefaultTableCellRenderer centre = new DefaultTableCellRenderer();
        centre.setHorizontalAlignment(SwingConstants.CENTER);
        colonnes.getColumn(0).setCellRenderer(centre);
        colonnes.getColumn(1).setCellRenderer(centre);
        colonnes.getColumn(3).setCellRenderer(centre);
        colonnes.getColumn(4).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(SwingConstants.CENTER);
                setFont(getFont().deriveFont(Font.BOLD));
                if (!isSelected && value instanceof Integer) {
                    int score = (Integer) value;
                    if (score >= 7) {
                        setForeground(new Color(220, 53, 69));
                    } else if (score >= 4) {
                        setForeground(new Color(217, 130, 0));
                    } else {
                        setForeground(new Color(40, 167, 69));
                    }
                }
                return c;
            }
        });
    }

    // Met à jour tout l'affichage (statistiques, tableau, graphique) à partir du gestionnaire.
    // À appeler uniquement depuis le thread graphique : constructeur, clic sur un bouton, ou SwingUtilities.invokeLater.
    public void refresh() {
        // 0. TITRE : indique si les événements sont enregistrés dans MySQL
        if (this.database.isAvailable()) {
            this.setTitle("CyberWatch - MySQL connecté");
        } else {
            this.setTitle("CyberWatch - sans base de données");
        }

        // 1. STATISTIQUES (valeurs seules, les titres sont déjà dans les cartes)
        this.labelTotal.setText(String.valueOf(this.manager.getTotalEvent()));
        this.labelEchecs.setText(String.valueOf(this.manager.getTotalFailureLogin()));
        this.labelSuspectes.setText(String.valueOf(this.manager.getTotalSuspiciousActivity()));
        this.labelCritiques.setText(String.valueOf(this.manager.getTotalCriticalEvent()));
        if (this.manager.getTotalEvent() == 0) {
            this.labelMinMax.setText("- / -");
        } else {
            int[] minMax = this.manager.getMaxMinScore();
            this.labelMinMax.setText(minMax[0] + " / " + minMax[1]);
        }

        // 2. TABLEAU : l'événement le plus récent est affiché en haut
        this.tableModel.setEvents(this.manager.getJournal());

        // 3. GRAPHIQUE
        int[] repartition = this.manager.getRepartitionScore();

        int maxEvt = 0;
        for (int val : repartition) {
            if (val > maxEvt) {
                maxEvt = val;
            }
        }
        if (maxEvt == 0) {
            maxEvt = 1;
        }

        for (int score = 0; score < this.barres.length; score++) {
            this.barres[score].setMaximum(maxEvt);
            this.barres[score].setValue(repartition[score]);
            this.barres[score].setString(repartition[score] + " événement(s)");
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (e.getSource() == this.boutonAnalyse) {
            if (this.simulateur == null) {
                this.startSimulation();
            } else {
                this.stopSimulation();
            }
        }

        if (e.getSource() == this.boutonActualiser) {
            if (this.database.isAvailable()) {
                this.boutonActualiser.setEnabled(false);
                new Thread(() -> {
                    List<SecurityEvent> depuisBase = this.database.loadEvents();
                    SwingUtilities.invokeLater(() -> {
                        if (this.database.isAvailable()) {
                            this.manager.replaceEvents(depuisBase);
                        }
                        this.refresh();
                        this.boutonActualiser.setEnabled(true);
                    });
                }, "Actualisation-BD").start();
            } else {
                this.refresh();
            }
        }

        if (e.getSource() == this.boutonReinitialiser) {
            this.stopSimulation();
            SwingUtilities.invokeLater(() -> {
                this.database.clearEvents();
                this.manager.clearJournal();
                this.refresh();
            });
        }
    }

    private void startSimulation() {
        int maxId = 0;
        for (SecurityEvent evenement : this.manager.getJournal()) {
            if (evenement.getId() > maxId) {
                maxId = evenement.getId();
            }
        }
        EventSimulator.reserveIdsAfter(maxId);

        this.simulateur = new EventSimulator(this.manager, this.database, () -> this.refresh());
        this.threadSimulation = new Thread(this.simulateur, "Simulation");
        this.threadSimulation.start();
        this.boutonAnalyse.setText("Arrêter l'analyse");
    }

    private void stopSimulation() {
        if (this.simulateur != null) {
            this.simulateur.stop();
            try {
                this.threadSimulation.join(1000);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            this.simulateur = null;
            this.threadSimulation = null;
            this.boutonAnalyse.setText("Lancer l'analyse");
        }
    }

    private JLabel creerCarteStat(JPanel parent, String titre, Color couleurAccent) {
        JPanel carte = new JPanel(new BorderLayout(0, 4));
        carte.setBackground(Color.WHITE);
        carte.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, couleurAccent),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)
        ));

        JLabel labelTitre = new JLabel(titre.toUpperCase());
        labelTitre.setFont(new Font("Segoe UI", Font.BOLD, 11));
        labelTitre.setForeground(new Color(108, 117, 125));

        JLabel labelValeur = new JLabel("0");
        labelValeur.setFont(new Font("Segoe UI", Font.BOLD, 22));
        labelValeur.setForeground(new Color(33, 37, 41));

        carte.add(labelTitre, BorderLayout.NORTH);
        carte.add(labelValeur, BorderLayout.CENTER);
        parent.add(carte);
        return labelValeur;
    }
}