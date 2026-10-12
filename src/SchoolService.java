import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** All school data and calculations live here; no database is used. */
public class SchoolService {
    private final ArrayList<Student> students = new ArrayList<>();
    private final ArrayList<Teacher> teachers = new ArrayList<>();
    private final ArrayList<Attendance> attendance = new ArrayList<>();
    private final ArrayList<ExamResult> results = new ArrayList<>();
    private final ArrayList<Fee> fees = new ArrayList<>();

    // Small nested classes keep the project to six main source files.
    public static class ExamResult {
        private final String studentId;
        private final int english, mathematics, science;
        public ExamResult(String id, int english, int mathematics, int science) {
            this.studentId = id; this.english = english;
            this.mathematics = mathematics; this.science = science;
        }
        public String getStudentId() { return studentId; }
        public int getEnglish() { return english; }
        public int getMathematics() { return mathematics; }
        public int getScience() { return science; }
        public int getTotal() { return english + mathematics + science; }
        public double getPercentage() { return getTotal() / 3.0; }
        public boolean isPassed() { return english >= 35 && mathematics >= 35 && science >= 35; }
        public String getGrade() {
            if (!isPassed()) return "F";
            double p = getPercentage();
            return p >= 90 ? "A+" : p >= 80 ? "A" : p >= 70 ? "B" : p >= 60 ? "C" : p >= 50 ? "D" : "E";
        }
    }
    public static class Fee {
        private final String studentId;
        private final int amount, paid;
        public Fee(String id, int amount, int paid) { this.studentId = id; this.amount = amount; this.paid = paid; }
        public String getStudentId() { return studentId; }
        public int getAmount() { return amount; }
        public int getPaid() { return paid; }
        public int getBalance() { return amount - paid; }
    }

    public SchoolService() {
        saveStudent(new Student("S001", "Aarav Sharma", "10", "A", "1", "Raj Sharma", "9876543210"), false);
        saveStudent(new Student("S002", "Ananya Patel", "10", "A", "2", "Meera Patel", "9876543211"), false);
        saveStudent(new Student("S003", "Rohan Kumar", "9", "B", "1", "Sunil Kumar", "9876543212"), false);
        teachers.add(new Teacher("T001", "Priya Nair", "English"));
        teachers.add(new Teacher("T002", "Arjun Rao", "Mathematics"));
        teachers.add(new Teacher("T003", "Neha Singh", "Science"));
        markAttendance("S001", LocalDate.now(), true);
        markAttendance("S002", LocalDate.now(), false);
        markAttendance("S003", LocalDate.now(), true);
        saveMarks("S001", 88, 92, 85); saveMarks("S002", 76, 81, 79); saveMarks("S003", 62, 70, 68);
        fees.set(0, new Fee("S001", 12000, 8000));
        fees.set(1, new Fee("S002", 12000, 12000));
    }
    public synchronized List<Student> getStudents() { return new ArrayList<>(students); }
    public synchronized List<Teacher> getTeachers() { return new ArrayList<>(teachers); }
    public synchronized List<Attendance> getAttendance() { return new ArrayList<>(attendance); }
    public synchronized List<ExamResult> getResults() { return new ArrayList<>(results); }
    public synchronized List<Fee> getFees() { return new ArrayList<>(fees); }
    public synchronized long getClassCount() { return students.stream().map(Student::getSchoolClass).distinct().count(); }
    public synchronized Student findStudent(String id) {
        return students.stream().filter(s -> s.getId().equals(id)).findFirst().orElse(null);
    }
    public String childForParent(String username) { return "parent".equals(username) ? "S001" : null; }
    private String required(String value, String label) {
        if (value == null || value.isBlank() || value.length() > 100)
            throw new IllegalArgumentException(label + " is required and must be at most 100 characters.");
        return value.trim();
    }
    public synchronized void saveStudent(Student s, boolean update) {
        String id = required(s.getId(), "Student ID");
        if (!id.matches("[A-Za-z0-9_-]{1,20}")) throw new IllegalArgumentException("ID must use 1–20 letters, digits, underscores or hyphens.");
        Student clean = new Student(id, required(s.getName(), "Name"), required(s.getSchoolClass(), "Class"),
            required(s.getSection(), "Section"), required(s.getRoll(), "Roll number"),
            required(s.getParent(), "Parent name"), required(s.getContact(), "Contact number"));
        if (!clean.getRoll().matches("[1-9][0-9]{0,5}")) throw new IllegalArgumentException("Roll number must be a positive number of at most 6 digits.");
        if (!clean.getContact().matches("[0-9+ ()-]{7,20}")) throw new IllegalArgumentException("Enter a valid contact number (7–20 characters).");
        Student old = findStudent(id);
        if (update && old == null) throw new IllegalArgumentException("Student no longer exists.");
        if (!update && old != null) throw new IllegalArgumentException("Student ID already exists.");
        for (Student other : students) {
            if (!other.getId().equals(id) && other.getSchoolClass().equalsIgnoreCase(clean.getSchoolClass())
                && other.getSection().equalsIgnoreCase(clean.getSection()) && other.getRoll().equals(clean.getRoll()))
                throw new IllegalArgumentException("This class and section already have that roll number.");
        }
        if (update) students.set(students.indexOf(old), clean);
        else { students.add(clean); fees.add(new Fee(id, 12000, 0)); }
    }
    public synchronized void deleteStudent(String id) {
        if (findStudent(id) == null) throw new IllegalArgumentException("Student no longer exists.");
        students.removeIf(s -> s.getId().equals(id));
        attendance.removeIf(a -> a.getStudentId().equals(id));
        results.removeIf(r -> r.getStudentId().equals(id));
        fees.removeIf(f -> f.getStudentId().equals(id));
    }
    public synchronized void markAttendance(String id, LocalDate date, boolean present) {
        if (findStudent(id) == null) throw new IllegalArgumentException("Choose an existing student.");
        if (date.isAfter(LocalDate.now())) throw new IllegalArgumentException("Attendance date cannot be in the future.");
        attendance.removeIf(a -> a.getStudentId().equals(id) && a.getDate().equals(date));
        attendance.add(new Attendance(id, date, present));
    }
    public synchronized void saveMarks(String id, int english, int mathematics, int science) {
        if (findStudent(id) == null) throw new IllegalArgumentException("Choose an existing student.");
        if (english < 0 || english > 100 || mathematics < 0 || mathematics > 100 || science < 0 || science > 100)
            throw new IllegalArgumentException("Each subject mark must be between 0 and 100.");
        results.removeIf(r -> r.getStudentId().equals(id));
        results.add(new ExamResult(id, english, mathematics, science));
    }
}
