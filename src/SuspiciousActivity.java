public class SuspiciousActivity extends SecurityEvent{
    private String activityType;
    private int severityLevel;
    private int dataVolumeMo;
    public SuspiciousActivity (String activityType, int severityLevel, int dataVolumeMo, int id, String ipAddress, String date){
        super(id, ipAddress, date);
        this.activityType = activityType;
        this.severityLevel = severityLevel;
        this.dataVolumeMo = dataVolumeMo;
    }

    public String getActivityType(){
        return this.activityType;
    }

    public int getSeverityLevel(){
        return this.severityLevel;
    }

    public int getDataVolumeMo(){
        return this.dataVolumeMo;
    }

    @Override
    public int getRiskScore() {
        int score = 0;
        if ("Téléchargements massif".equals(this.activityType)) {
            score += 4;
        } else if ("Modification de mot de passe".equals(this.activityType)) {
            score += 3;
        } else if ("Scan de ports".equals(this.activityType)) {
            score += 2;
        }
    
        if (this.severityLevel >= 4) {
            score += 3;
        } else if (this.severityLevel == 3) {
            score += 2;
        } else if (this.severityLevel == 2) {
            score += 1;
        }
    
        if (this.dataVolumeMo > 50000) {
            score += 2;
        } else if (this.dataVolumeMo > 15000) {
            score += 1;
        }
        return score;
    }

    @Override
    public String toString() {
        return super.toString() + " | Type d'activité : " + this.activityType + " | Niveau de gravité AntiVirus " + this.severityLevel + " | Taille des données transférées " + this.dataVolumeMo;
    }
}
