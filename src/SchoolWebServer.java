import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Routes browser requests, checks permissions and renders HTML without JavaScript. */
public class SchoolWebServer {
    private final SchoolService school;
    private final Path publicFolder;
    private final Map<String, Session> sessions = new HashMap<>();
    private record Session(String username, String role, String csrf, long expires) {}
    public SchoolWebServer(SchoolService school, Path publicFolder) {
        this.school = school; this.publicFolder = publicFolder;
    }
    public void start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 8080), 0);
        server.createContext("/", this::handle);
        server.start();
    }
    private static String h(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;")
            .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private Map<String, String> parse(String raw) {
        Map<String, String> fields = new HashMap<>();
        if (raw != null && !raw.isEmpty()) for (String pair : raw.split("&")) {
            String[] parts = pair.split("=", 2);
            fields.put(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                parts.length == 2 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "");
        }
        return fields;
    }
    private Session session(HttpExchange x) {
        String cookie = x.getRequestHeaders().getFirst("Cookie");
        if (cookie != null) for (String item : cookie.split(";")) {
            if (item.trim().startsWith("schoolSession=")) {
                String token = item.trim().substring("schoolSession=".length());
                Session s = sessions.get(token);
                if (s != null && s.expires() > System.currentTimeMillis()) return s;
                sessions.remove(token);
            }
        }
        return null;
    }
    private void send(HttpExchange x, int status, String body, String type) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        x.getResponseHeaders().set("Cache-Control", "no-store");
        x.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        x.getResponseHeaders().set("Content-Security-Policy", "default-src 'none'; style-src 'self'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'");
        x.sendResponseHeaders(status, bytes.length);
        try (var out = x.getResponseBody()) { out.write(bytes); }
    }
    private void redirect(HttpExchange x, String location) throws IOException {
        x.getResponseHeaders().set("Location", location);
        x.sendResponseHeaders(303, -1); x.close();
    }
    private String document(String title, String content) {
        return "<!doctype html><html lang='en'><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>"
            + "<title>" + h(title) + " | School Management</title><link rel='stylesheet' href='/style.css'></head><body>" + content + "</body></html>";
    }
    private String login(String error) {
        return document("Login", "<main class='login-shell'><section class='login-story'>"
            + "<div class='school-brand'><span class='brand-mark'>S</span><div>Sunrise<span>PUBLIC SCHOOL</span></div></div>"
            + "<div class='story-content'><span class='story-tag'>A connected school community</span>"
            + "<h1>One school.<br>Endless possibilities.</h1><p>A little less paperwork.<br>A lot more room for learning.</p>"
            + "<div class='school-scene' aria-hidden='true'><div class='scene-sun'></div><div class='scene-cloud'></div>"
            + "<div class='scene-ground'></div><div class='school-wing left-wing'></div><div class='school-wing right-wing'></div>"
            + "<div class='school-building'><div class='school-roof'></div><div class='school-clock'>✦</div><div class='school-windows'></div><div class='school-door'></div></div>"
            + "<div class='scene-tree tree-left'></div><div class='scene-tree tree-right'></div></div>"
            + "<div class='story-features'><span>Academics</span><span>Administration</span><span>Family connections</span></div></div>"
            + "<p class='story-footer'>Integrated School Academic and Administrative Management System</p></section>"
            + "<section class='login-side'><div class='login'><span class='eyebrow'>YOUR SCHOOL, SIMPLIFIED</span>"
            + "<h2>Welcome back</h2><p class='muted'>Sign in to your school workspace.</p>"
            + (error.isEmpty() ? "" : "<p class='alert error' role='alert'>" + h(error) + "</p>")
            + "<form method='post' action='/login'><label>Username<input name='username' type='text' placeholder='Enter your username' autocomplete='username' required autofocus maxlength='100'></label>"
            + "<label>Password<input name='password' type='password' placeholder='Enter your password' autocomplete='current-password' required maxlength='100'></label>"
            + "<button>Sign in <span aria-hidden='true'>→</span></button></form>"
            + "<details open class='demo-logins'><summary>Try a demo account</summary><p>Choose a role and use its credentials to explore.</p>"
            + "<div class='demo-grid'><div><strong>Admin</strong><code>admin / admin123</code></div><div><strong>Principal</strong><code>principal / principal123</code></div>"
            + "<div><strong>Teacher</strong><code>teacher / teacher123</code></div><div><strong>Parent</strong><code>parent / parent123</code></div></div></details>"
            + "<p class='note'>Demonstration credentials only; not production authentication.<br>Records reset when the server stops.</p></div>"
            + "<p class='login-footer'>School Management System · College mini-project</p></section></main>");
    }
    private boolean allowed(Session s, String path) {
        return switch (path) {
            case "/dashboard", "/logout", "/students", "/results", "/attendance" -> true;
            case "/student-form", "/student-save", "/student-delete", "/delete-confirm" -> s.role().equals("admin");
            case "/teachers" -> s.role().equals("admin") || s.role().equals("principal");
            case "/fees" -> s.role().equals("admin") || s.role().equals("parent");
            case "/summary" -> s.role().equals("principal");
            case "/attendance-save", "/marks", "/marks-save" -> s.role().equals("teacher");
            default -> false;
        };
    }
    private String csrf(Session s) { return "<input type='hidden' name='csrf' value='" + s.csrf() + "'>"; }
    private String nav(String path, String label) { return "<a href='" + path + "'>" + label + "</a>"; }
    private String icon(String name) {
        String shape = switch (name) {
            case "Dashboard" -> "<rect x='3' y='3' width='7' height='7' rx='1'/><rect x='14' y='3' width='7' height='7' rx='1'/><rect x='3' y='14' width='7' height='7' rx='1'/><rect x='14' y='14' width='7' height='7' rx='1'/>";
            case "Attendance" -> "<rect x='3' y='5' width='18' height='16' rx='2'/><path d='M7 3v4m10-4v4M3 11h18m-12 5 2 2 4-4'/>";
            case "Fee Details" -> "<rect x='3' y='5' width='18' height='14' rx='2'/><path d='M3 10h18m-5 5h2'/>";
            case "Examination Results", "Enter Student Marks", "School Summary" -> "<path d='M7 3h10l3 3v15H4V3h3m4 5h5m-9 5h9m-9 4h6'/>";
            default -> "<circle cx='9' cy='7' r='3'/><path d='M3 21v-3a6 6 0 0 1 12 0v3m1-17a3 3 0 0 1 0 6m2 4a5 5 0 0 1 3 4v3'/>";
        };
        return "<svg viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='1.7' stroke-linecap='round' stroke-linejoin='round' aria-hidden='true'>" + shape + "</svg>";
    }
    private String menuLink(String path, String label, String active) {
        return "<a href='" + path + "'" + (path.equals(active) ? " class='active' aria-current='page'" : "") + ">" + icon(label) + "<span>" + label + "</span></a>";
    }
    private String layout(Session s, String title, String content, String message) {
        String active = switch (title) {
            case "Dashboard" -> "/dashboard";
            case "Student Management", "Child Profile", "Student Details", "Delete Student" -> "/students";
            case "Teacher Details" -> "/teachers";
            case "Attendance" -> "/attendance";
            case "Enter Student Marks" -> "/marks";
            case "Examination Results" -> "/results";
            case "Fee Details" -> "/fees";
            case "School Summary" -> "/summary";
            default -> "";
        };
        String menu = menuLink("/dashboard", "Dashboard", active) + menuLink("/students", s.role().equals("parent") ? "Child Profile" : "Students", active);
        if (s.role().equals("admin") || s.role().equals("principal")) menu += menuLink("/teachers", "Teacher Details", active);
        if (!s.role().equals("admin")) menu += menuLink("/attendance", "Attendance", active) + menuLink("/results", "Examination Results", active);
        if (s.role().equals("teacher")) menu += menuLink("/marks", "Enter Student Marks", active);
        if (s.role().equals("admin") || s.role().equals("parent")) menu += menuLink("/fees", "Fee Details", active);
        if (s.role().equals("principal")) menu += menuLink("/summary", "School Summary", active);
        return document(title, "<a class='skip-link' href='#main'>Skip to content</a><aside>"
            + "<div class='school-brand'><span class='brand-mark'>S</span><div>Sunrise<span>PUBLIC SCHOOL</span></div></div>"
            + "<p class='nav-label'>WORKSPACE</p><nav aria-label='Main navigation'>" + menu + "</nav>"
            + "<div class='sidebar-bottom'><div class='school-term'><span class='live-dot'></span>School workspace<p>Learning, all in one place.</p></div>"
            + "<form method='post' action='/logout'>" + csrf(s) + "<button class='logout'>↪ &nbsp; Logout</button></form></div></aside>"
            + "<div class='app-shell'><div class='topbar'><span>School Management System</span><div class='account'><span class='avatar'>"
            + h(s.username().substring(0, 1).toUpperCase(java.util.Locale.ROOT)) + "</span><div><strong>" + h(s.username()) + "</strong><small>" + h(s.role()) + " account</small></div></div></div>"
            + "<main id='main' class='workspace'><header><div><p class='eyebrow'>SUNRISE PUBLIC SCHOOL / " + h(s.role()) + "</p><h1>" + h(title)
            + "</h1><p class='page-description'>" + description(title) + "</p></div><span class='date-badge'>" + LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy", java.util.Locale.ENGLISH)) + "</span></header>"
            + (message.isEmpty() ? "" : "<p class='alert' role='status'>✓ &nbsp;" + h(message) + "</p>") + content
            + "<footer><span>Sunrise Public School</span><span>Demo workspace · Records reset after restart</span></footer></main></div>");
    }
    private String description(String title) {
        return switch (title) {
            case "Dashboard" -> "A clear view of your school day. Everything you need, right here.";
            case "Student Management" -> "Manage student profiles and keep your school records organised.";
            case "Child Profile" -> "Your child's school information, in one place.";
            case "Attendance" -> "Stay up to date with student presence and participation.";
            case "Examination Results" -> "Follow progress across English, Mathematics and Science.";
            case "Teacher Details" -> "Meet the people helping our students grow.";
            case "Fee Details" -> "View annual fees, payments and outstanding balances.";
            case "Enter Student Marks" -> "Record subject marks and calculate student results.";
            case "Student Details" -> "Complete the details below to keep the student profile up to date.";
            default -> "Academic and administrative information for your school.";
        };
    }
    private void handle(HttpExchange x) throws IOException {
        try {
            String path = x.getRequestURI().getPath();
            String method = x.getRequestMethod();
            if (!method.equals("GET") && !method.equals("POST")) {
                x.getResponseHeaders().set("Allow", "GET, POST");
                send(x, 405, "Method not allowed", "text/plain"); return;
            }
            Map<String, String> q = parse(x.getRequestURI().getRawQuery());
            Map<String, String> form = new HashMap<>();
            if (method.equals("POST")) {
                String type = x.getRequestHeaders().getFirst("Content-Type");
                if (type == null || !type.startsWith("application/x-www-form-urlencoded")) {
                    send(x, 415, "Use URL-encoded forms.", "text/plain"); return;
                }
                byte[] body = x.getRequestBody().readNBytes(16385);
                if (body.length > 16384) { send(x, 413, "Form too large", "text/plain"); return; }
                form = parse(new String(body, StandardCharsets.UTF_8));
            }
            if (path.equals("/style.css") && method.equals("GET")) {
                send(x, 200, Files.readString(publicFolder.resolve("style.css")), "text/css"); return;
            }
            Session s = session(x);
            if (path.equals("/") || path.equals("/login")) {
                if (method.equals("GET")) {
                    if (s != null) redirect(x, "/dashboard"); else send(x, 200, login(""), "text/html");
                    return;
                }
                String user = form.getOrDefault("username", "").trim();
                if ((user.equals("admin") || user.equals("principal") || user.equals("teacher") || user.equals("parent"))
                    && form.getOrDefault("password", "").equals(user + "123")) {
                    sessions.entrySet().removeIf(e -> e.getValue().expires() <= System.currentTimeMillis());
                    String token = UUID.randomUUID().toString();
                    sessions.put(token, new Session(user, user, UUID.randomUUID().toString(), System.currentTimeMillis() + 3600000));
                    x.getResponseHeaders().set("Set-Cookie", "schoolSession=" + token + "; Path=/; HttpOnly; SameSite=Strict; Max-Age=3600");
                    redirect(x, "/dashboard");
                } else send(x, 401, login("Invalid username or password."), "text/html");
                return;
            }
            if (s == null) { redirect(x, "/login"); return; }
            if (!allowed(s, path)) { send(x, 403, layout(s, "Access denied", "<p>Your role cannot access this page.</p>", ""), "text/html"); return; }
            boolean mutation = path.equals("/logout") || path.equals("/student-save") || path.equals("/student-delete")
                || path.equals("/attendance-save") || path.equals("/marks-save");
            if (mutation != method.equals("POST")) {
                send(x, 405, "Incorrect request method", "text/plain"); return;
            }
            if (mutation) {
                if (!s.csrf().equals(form.get("csrf"))) { send(x, 403, "Invalid form token. Reload the page.", "text/plain"); return; }
                if (path.equals("/logout")) {
                    Session current = s;
                    sessions.values().removeIf(value -> value == current);
                    x.getResponseHeaders().set("Set-Cookie", "schoolSession=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0");
                    redirect(x, "/login"); return;
                }
                try {
                    switch (path) {
                        case "/student-save" -> school.saveStudent(new Student(form.get("id"), form.get("name"), form.get("class"),
                            form.get("section"), form.get("roll"), form.get("parent"), form.get("contact")), "yes".equals(form.get("update")));
                        case "/student-delete" -> school.deleteStudent(form.get("id"));
                        case "/attendance-save" -> {
                            String status = form.getOrDefault("status", "");
                            if (!status.equals("Present") && !status.equals("Absent")) throw new IllegalArgumentException("Choose Present or Absent.");
                            school.markAttendance(form.get("id"), LocalDate.parse(form.getOrDefault("date", "")), status.equals("Present"));
                        }
                        case "/marks-save" -> school.saveMarks(form.get("id"), Integer.parseInt(form.getOrDefault("english", "")),
                            Integer.parseInt(form.getOrDefault("mathematics", "")), Integer.parseInt(form.getOrDefault("science", "")));
                    }
                    String dest = path.startsWith("/student") ? "/students" : path.startsWith("/attendance") ? "/attendance" : "/results";
                    redirect(x, dest + "?message=" + encode("Changes saved successfully."));
                } catch (RuntimeException error) {
                    send(x, 400, layout(s, "Check your input", "<p>" + h(error instanceof IllegalArgumentException ? error.getMessage() : "Enter a valid date and all required values.")
                        + "</p><p>Use your browser Back button to correct the form.</p>", ""), "text/html");
                }
                return;
            }
            String title = "Dashboard", content;
            switch (path) {
                case "/students" -> { title = s.role().equals("parent") ? "Child Profile" : "Student Management"; content = students(s, q.getOrDefault("search", "")); }
                case "/student-form" -> { title = "Student Details"; content = studentForm(s, q.get("id")); }
                case "/delete-confirm" -> {
                    title = "Delete Student"; Student student = school.findStudent(q.get("id"));
                    if (student == null) throw new IllegalArgumentException("Student not found.");
                    content = "<section class='panel'><p>Delete " + h(student.getName()) + " (" + h(student.getId())
                        + ") and their attendance, marks and fee records?</p><form method='post' action='/student-delete'>" + csrf(s)
                        + "<input type='hidden' name='id' value='" + h(student.getId()) + "'><button class='danger'>Delete Student</button> "
                        + nav("/students", "Cancel") + "</form></section>";
                }
                case "/teachers" -> { title = "Teacher Details"; content = teachers(); }
                case "/attendance" -> { title = "Attendance"; content = attendance(s); }
                case "/marks" -> { title = "Enter Student Marks"; content = marks(s); }
                case "/results" -> { title = "Examination Results"; content = results(s); }
                case "/fees" -> { title = "Fee Details"; content = fees(s); }
                case "/summary" -> { title = "School Summary"; content = summary(); }
                default -> content = dashboard(s);
            }
            send(x, 200, layout(s, title, content, q.getOrDefault("message", "")), "text/html");
        } catch (IllegalArgumentException error) {
            send(x, 400, document("Invalid request", "<main class='login'><h1>Invalid request</h1><p>" + h(error.getMessage())
                + "</p><a href='/dashboard'>Return to dashboard</a></main>"), "text/html");
        } catch (Exception error) {
            error.printStackTrace();
            send(x, 500, "Unable to process this request.", "text/plain");
        } finally { x.close(); }
    }
    private boolean visible(Session s, String id) {
        return !s.role().equals("parent") || id.equals(school.childForParent(s.username()));
    }
    private String card(String label, String value) {
        return "<div class='card'><div class='card-top'><p>" + label + "</p><span class='card-icon'>" + icon(label) + "</span></div><strong>" + h(value)
            + "</strong><span class='card-caption'>" + (label.equals("Total Students") ? "Enrolled in your school" : label.equals("Total Teachers") ? "Supporting our learners" : "Across current enrolments") + "</span></div>";
    }
    private String summary() {
        return "<div class='cards'>" + card("Total Students", "" + school.getStudents().size())
            + card("Total Teachers", "" + school.getTeachers().size()) + card("Total Classes", "" + school.getClassCount())
            + "</div><section class='panel school-overview'><div><span class='eyebrow'>OUR LEARNING COMMUNITY</span><h2>School at a glance</h2>"
            + "<p>Small steps today. Bright futures tomorrow.</p></div><div class='overview-details'><div><span>School</span><strong>Sunrise Public School</strong></div>"
            + "<div><span>Core subjects</span><strong>English · Mathematics · Science</strong></div><div><span>Class count</span><strong>Distinct classes in student records</strong></div></div></section>";
    }
    private String shortcut(String path, String title, String description, String iconName) {
        return "<a class='shortcut' href='" + path + "'><span class='shortcut-icon'>" + icon(iconName) + "</span><strong>" + title
            + "<span aria-hidden='true'>↗</span></strong><p>" + description + "</p></a>";
    }
    private String dashboard(Session s) {
        String out = "<section class='welcome-banner'><div><span class='eyebrow'>LET’S MAKE TODAY A GOOD DAY</span><h2>Welcome to your workspace.</h2>"
            + "<p>" + (s.role().equals("parent") ? "Stay connected to your child's learning journey." : "Keep your school moving forward, one task at a time.") + "</p></div>"
            + "<span class='welcome-art' aria-hidden='true'>✦</span></section>";
        if (s.role().equals("parent")) {
            Student child = school.findStudent(school.childForParent(s.username()));
            out += "<section class='panel child-card'><span class='child-avatar'>" + (child == null ? "—" : h(child.getName().substring(0, 1)))
                + "</span><div><span class='eyebrow'>YOUR CHILD</span><h2>" + (child == null ? "No linked student record" : h(child.getName()))
                + "</h2><p>" + (child == null ? "Please contact your school administrator." : "Class " + h(child.getSchoolClass()) + " · Section " + h(child.getSection()) + " · " + h(child.getId())) + "</p></div></section>";
        } else out += "<div class='cards'>" + card("Total Students", "" + school.getStudents().size()) + card("Total Teachers", "" + school.getTeachers().size())
            + card("Total Classes", "" + school.getClassCount()) + "</div>";
        out += "<div class='section-heading'><h2>Quick actions</h2><span>Your everyday essentials</span></div><div class='shortcut-grid'>";
        if (s.role().equals("admin")) out += shortcut("/student-form", "Add a student", "Create a new student profile.", "Students");
        out += shortcut("/students", s.role().equals("parent") ? "Child profile" : "Student directory", "View profiles and student information.", "Students");
        if (s.role().equals("admin") || s.role().equals("principal")) out += shortcut("/teachers", "Teaching team", "Explore teacher and subject details.", "Teachers");
        if (!s.role().equals("admin")) out += shortcut("/attendance", s.role().equals("teacher") ? "Mark attendance" : "View attendance", "Keep track of school participation.", "Attendance");
        if (s.role().equals("teacher")) out += shortcut("/marks", "Enter marks", "Record and update examination scores.", "Enter Student Marks");
        else if (!s.role().equals("admin")) out += shortcut("/results", "Examination results", "See subject scores and progress.", "Examination Results");
        if (s.role().equals("admin") || s.role().equals("parent")) out += shortcut("/fees", "Fee overview", "Check payments and remaining balances.", "Fee Details");
        return out + "</div><section class='info-strip'><span class='info-icon'>i</span><p><strong>A shared place for school life.</strong> "
            + "Use the navigation to explore your academic and administrative records.</p></section>";
    }
    private String input(String label, String name, String value, String type, boolean readonly) {
        return "<label>" + label + "<input name='" + name + "' type='" + type + "' value='" + h(value)
            + "' required maxlength='100'" + (readonly ? " readonly" : "") + "></label>";
    }
    private String studentForm(Session s, String id) {
        Student st = id == null ? null : school.findStudent(id);
        if (id != null && st == null) throw new IllegalArgumentException("Student not found.");
        return "<section class='panel'><h2>" + (st == null ? "Add Student" : "Update Student")
            + "</h2><form class='grid-form' method='post' action='/student-save'>" + csrf(s)
            + "<input type='hidden' name='update' value='" + (st == null ? "no" : "yes") + "'>"
            + input("Student ID", "id", st == null ? "" : st.getId(), "text", st != null)
            + input("Student Name", "name", st == null ? "" : st.getName(), "text", false)
            + input("Class", "class", st == null ? "" : st.getSchoolClass(), "text", false)
            + input("Section", "section", st == null ? "" : st.getSection(), "text", false)
            + input("Roll Number", "roll", st == null ? "" : st.getRoll(), "text", false)
            + input("Parent Name", "parent", st == null ? "" : st.getParent(), "text", false)
            + input("Contact Number", "contact", st == null ? "" : st.getContact(), "tel", false)
            + "<div class='actions'><button>Save Student</button><a href='/students'>Cancel</a></div></form></section>";
    }
    private String tableStart(String... headings) {
        String out = "<div class='table-wrap' tabindex='0' role='region' aria-label='School records'><table><thead><tr>";
        for (String heading : headings) out += "<th scope='col'>" + heading + "</th>";
        return out + "</tr></thead><tbody>";
    }
    private String row(String... values) {
        String out = "<tr>"; for (String value : values) {
            boolean status = java.util.Set.of("Present", "Absent", "Pass", "Fail", "Paid", "Pending").contains(value);
            out += "<td>" + (status ? "<span class='status " + value.toLowerCase(java.util.Locale.ROOT) + "'>" + h(value) + "</span>" : h(value)) + "</td>";
        } return out + "</tr>";
    }
    private String tableEnd(int count, int columns) {
        return (count == 0 ? "<tr><td colspan='" + columns + "'><div class='empty-state'><strong>No records to display</strong><p>Try another search or add a student to get started.</p></div></td></tr>" : "") + "</tbody></table></div>";
    }
    private String students(Session s, String query) {
        String out = "";
        if (!s.role().equals("parent")) out += "<form class='search' method='get' action='/students'><label>Search by ID, name or class<input name='search' value='" + h(query)
            + "' maxlength='100'></label><button>Search</button><a href='/students'>Clear</a></form>";
        boolean admin = s.role().equals("admin");
        if (admin) out += "<p><a class='button' href='/student-form'>Add Student</a></p>";
        out += tableStart("ID", "Name", "Class", "Section", "Roll", "Parent", "Contact", admin ? "Actions" : "Profile").replace("table-wrap", "table-wrap student-table");
        int count = 0;
        for (Student st : school.getStudents()) {
            String term = query.toLowerCase(java.util.Locale.ROOT);
            if (!visible(s, st.getId()) || !(st.getId() + " " + st.getName() + " " + st.getSchoolClass()).toLowerCase(java.util.Locale.ROOT).contains(term)) continue;
            count++;
            String record = row(st.getId(), st.getName(), st.getSchoolClass(), st.getSection(), st.getRoll(), st.getParent(), st.getContact());
            out += record.substring(0, record.length() - 5) + "<td>" + (admin ? "<a href='/student-form?id=" + encode(st.getId())
                + "'>Edit</a> <a class='delete-link' href='/delete-confirm?id=" + encode(st.getId()) + "'>Delete</a>" : "—") + "</td></tr>";
        }
        return out + tableEnd(count, 8);
    }
    private String teachers() {
        String out = tableStart("Teacher ID", "Name", "Subject");
        for (Teacher t : school.getTeachers()) out += row(t.getId(), t.getName(), t.getSubject());
        return out + tableEnd(school.getTeachers().size(), 3);
    }
    private String selectStudent() {
        String out = "<label>Student<select name='id' required><option value=''>Select a student</option>";
        for (Student st : school.getStudents()) out += "<option value='" + h(st.getId()) + "'>" + h(st.getId() + " — " + st.getName()) + "</option>";
        return out + "</select></label>";
    }
    private String studentName(String id) { Student st = school.findStudent(id); return st == null ? id : st.getName(); }
    private String attendance(Session s) {
        String out = "";
        if (s.role().equals("teacher")) out += "<section class='panel'><h2>Mark Attendance</h2><p>Saving again updates the same student's attendance for that date.</p>"
            + "<form class='grid-form' method='post' action='/attendance-save'>" + csrf(s) + selectStudent()
            + input("Date", "date", LocalDate.now().toString(), "date", false)
            + "<label>Status<select name='status'><option>Present</option><option>Absent</option></select></label><div><button>Save Attendance</button></div></form></section>";
        out += tableStart("Student ID", "Student", "Date", "Status"); int count = 0;
        for (Attendance a : school.getAttendance()) if (visible(s, a.getStudentId())) {
            count++; out += row(a.getStudentId(), studentName(a.getStudentId()), a.getDate().toString(), a.isPresent() ? "Present" : "Absent");
        }
        return out + tableEnd(count, 4);
    }
    private String marks(Session s) {
        String out = "<section class='panel'><h2>Enter or update marks</h2><p>Each subject is out of 100. Saving replaces the student's previous result.</p>"
            + "<form class='grid-form' method='post' action='/marks-save'>" + csrf(s) + selectStudent();
        for (String subject : new String[]{"English", "Mathematics", "Science"}) out += "<label>" + subject + "<input type='number' name='"
            + subject.toLowerCase(java.util.Locale.ROOT) + "' min='0' max='100' required></label>";
        return out + "<div><button>Save Marks</button></div></form></section>";
    }
    private String results(Session s) {
        String out = "<p>Pass: at least 35 in every subject. Percentage = total / 300 × 100.</p>"
            + tableStart("Student", "English", "Mathematics", "Science", "Total / 300", "Percentage", "Result", "Grade"); int count = 0;
        for (SchoolService.ExamResult r : school.getResults()) if (visible(s, r.getStudentId())) {
            count++; out += row(studentName(r.getStudentId()), "" + r.getEnglish(), "" + r.getMathematics(), "" + r.getScience(), "" + r.getTotal(),
                String.format(java.util.Locale.ROOT, "%.2f%%", r.getPercentage()), r.isPassed() ? "Pass" : "Fail", r.getGrade());
        }
        return out + tableEnd(count, 8);
    }
    private String fees(Session s) {
        String out = "<p>Sample annual fee records in INR. New students receive a fee of INR 12,000 with no payment recorded.</p>"
            + tableStart("Student", "Annual Fee (INR)", "Paid (INR)", "Balance (INR)", "Status"); int count = 0;
        for (SchoolService.Fee f : school.getFees()) if (visible(s, f.getStudentId())) {
            count++; out += row(studentName(f.getStudentId()), "" + f.getAmount(), "" + f.getPaid(), "" + f.getBalance(), f.getBalance() == 0 ? "Paid" : "Pending");
        }
        return out + tableEnd(count, 5);
    }
}
