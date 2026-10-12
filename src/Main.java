import java.nio.file.Path;

/** Starts the application. Run from the SchoolManagementSystem folder. */
public class Main {
    public static void main(String[] args) throws Exception {
        new SchoolWebServer(new SchoolService(), Path.of("public")).start();
        System.out.println("School Management System: http://localhost:8080");
        System.out.println("Demo only. Records reset when the server stops. Press Ctrl+C to stop.");
    }
}
