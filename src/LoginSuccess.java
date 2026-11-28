public class LoginSuccess extends SecurityEvent{
    private String username;
    private boolean outsideWorkingHours;
    private boolean isNewDevice;
    public LoginSuccess(String username, boolean outsideWorkingHours, boolean isNewDevice, int id, String ipAddress, String date){
        super(id, ipAddress, date);
        this.username = username;
        this.outsideWorkingHours = outsideWorkingHours;
        this.isNewDevice = isNewDevice;
    }

    public String getUsername(){
        return this.username;
    }

    public boolean getOutsideWorkingHours(){
        return this.outsideWorkingHours;
    }

    public boolean getIsNewDevice(){
        return isNewDevice;
    }

    @Override
    public int getRiskScore(){
        int score = 0;
        if ("admin".equals(this.username)) {
            score += 4;
        }
        if (this.outsideWorkingHours) {
            score += 2;
        }
        if (this.isNewDevice) {
            score += 3;
        }
        return score;
    }

    @Override
    public String toString() {
        return super.toString() + " | Identifiant de connexion : " + this.username + " | Hors plage horaire standard " + this.outsideWorkingHours + " | Nouvel appareil " + this.isNewDevice;
    }
}
