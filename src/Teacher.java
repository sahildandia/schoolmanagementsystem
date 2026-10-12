public class Teacher {
    private final String id, name, subject;
    public Teacher(String id, String name, String subject) {
        this.id = id; this.name = name; this.subject = subject;
    }
    public String getId() { return id; }
    public String getName() { return name; }
    public String getSubject() { return subject; }
}
