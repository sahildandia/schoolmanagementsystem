/** An immutable student object: updates replace the object in the ArrayList. */
public class Student {
    private final String id, name, schoolClass, section, roll, parent, contact;
    public Student(String id, String name, String schoolClass, String section,
                   String roll, String parent, String contact) {
        this.id = id; this.name = name; this.schoolClass = schoolClass;
        this.section = section; this.roll = roll; this.parent = parent; this.contact = contact;
    }
    public String getId() { return id; }
    public String getName() { return name; }
    public String getSchoolClass() { return schoolClass; }
    public String getSection() { return section; }
    public String getRoll() { return roll; }
    public String getParent() { return parent; }
    public String getContact() { return contact; }
}
