public class LoginFailure extends SecurityEvent{
    private int nbFailure;
    public LoginFailure(int nbFailure, int id, String ipAddress, String date){
        super(id, ipAddress, date);
        this.nbFailure = nbFailure;
    }

    public int getNbFailure(){
        return this.nbFailure;
    }

    @Override
    public int getRiskScore() {
        int f = this.nbFailure;
        if (f > 10) {
            return 9;
        }
        if (f >= 8) {
            return 8;
        }
        if (f >= 5) {
            return 6;
        }
        if (f >= 3) {
            return 4;
        }
        return Math.max(0, f);
    }

    @Override
    public String toString() {
        return super.toString() + " | Échecs de connexion : " + this.nbFailure;
    }
}