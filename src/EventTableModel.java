import java.util.ArrayList;
import java.util.List;
import javax.swing.table.AbstractTableModel;

public class EventTableModel extends AbstractTableModel {

    private static final String[] COLONNES = {
        "Id", "Date/Heure", "Type d'événement", "Adresse IP", "Score de Risque", "Détails spécifiques"
    };
    private static final int MAX_LIGNES = 200;

    private List<SecurityEvent> eventsAffiches = new ArrayList<>();

    public void setEvents(List<SecurityEvent> journal) {
        this.eventsAffiches.clear();
        int debut = Math.max(0, journal.size() - MAX_LIGNES);
        // Ajout du plus récent au plus ancien
        for (int i = journal.size() - 1; i >= debut; i--) {
            this.eventsAffiches.add(journal.get(i));
        }
        this.fireTableDataChanged();
    }

    @Override
    public int getRowCount() {
        return this.eventsAffiches.size();
    }

    @Override
    public int getColumnCount() {
        return COLONNES.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLONNES[column];
    }

    @Override
    public Class<?> getColumnClass(int columnIndex) {
        if (columnIndex == 0 || columnIndex == 4) {
            return Integer.class; // Permet un tri numérique et non alphabétique
        }
        return String.class;
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex) {
        return false;
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        SecurityEvent e = this.eventsAffiches.get(rowIndex);
        switch (columnIndex) {
            case 0: return e.getId();
            case 1: return e.getDate();
            case 2: return e.getClass().getSimpleName();
            case 3: return e.getIpAddress();
            case 4: return e.getRiskScore();
            case 5: return this.formatDetails(e);
            default: return "";
        }
    }

    private String formatDetails(SecurityEvent e) {
        if (e instanceof SuspiciousActivity) {
            SuspiciousActivity a = (SuspiciousActivity) e;
            return a.getActivityType()
                    + "  •  Gravité " + a.getSeverityLevel() + "/5"
                    + "  •  " + a.getDataVolumeMo() + " Mo";
        }
        if (e instanceof LoginFailure) {
            LoginFailure f = (LoginFailure) e;
            int n = f.getNbFailure();
            return n + (n > 1 ? " échecs consécutifs" : " échec");
        }
        if (e instanceof LoginSuccess) {
            LoginSuccess s = (LoginSuccess) e;
            StringBuilder details = new StringBuilder(s.getUsername());
            if (s.getOutsideWorkingHours()) {
                details.append("  •  Hors horaires");
            }
            if (s.getIsNewDevice()) {
                details.append("  •  Nouvel appareil");
            }
            return details.toString();
        }
        return "";
    }

    
}