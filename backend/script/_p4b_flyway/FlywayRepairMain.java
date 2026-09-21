import org.flywaydb.core.Flyway;
public class FlywayRepairMain {
  public static void main(String[] args) {
    String url = args[0], user = args[1], pass = args[2], loc = args[3];
    Flyway flyway = Flyway.configure().dataSource(url, user, pass).locations(loc).load();
    flyway.repair();
    System.out.println("REPAIR_OK");
    flyway.validate();
    System.out.println("VALIDATE_OK");
  }
}