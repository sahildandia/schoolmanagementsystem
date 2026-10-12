# Integrated School Academic and Administrative Management System

A beginner-friendly college mini-project using Core Java, built-in `HttpServer`, HTML5 and CSS3. There is no database, JavaScript, framework, Maven or external library. All records are stored in Java `ArrayList` collections and reset when the server stops.

## Run on Windows (JDK 17 or newer)

Open PowerShell in the `SchoolManagementSystem` folder:

```powershell
mkdir out -Force
javac --release 17 -encoding UTF-8 -d out src/*.java
java -cp out Main
```

Keep this terminal running. In a second PowerShell window, open Chrome:

```powershell
Start-Process chrome.exe 'http://localhost:8080'
```

If Chrome is not on your PATH, open Google Chrome manually and enter `http://localhost:8080`. Stop the server with Ctrl+C. If port 8080 is occupied, stop the application using that port first. Run from this project folder so `public/style.css` can be found.

## Demonstration logins

| Role | Username | Password |
| --- | --- | --- |
| Admin | admin | admin123 |
| Principal | principal | principal123 |
| Teacher | teacher | teacher123 |
| Parent | parent | parent123 |

These are demonstration credentials, **not production authentication**. Sessions expire after one hour. The server only listens on the local computer. Passwords are hardcoded for a classroom demonstration.

## How to demonstrate

1. Admin: inspect summary cards, search students by ID/name/class, add a student, edit the student, then use Delete and confirm deletion. IDs must be unique and are fixed after creation. View sample teacher and fee records.
2. Principal: view students, teachers, attendance, examination results and school summary.
3. Teacher: select a student, choose a date, mark Present/Absent and save. Saving again for the same student/date updates that entry. Enter three marks from 0 to 100 and save; the previous result is replaced.
4. Parent: view only S001 (Aarav Sharma), including profile, attendance, results and fees. Query parameters cannot change the linked child. If S001 is deleted, the parent sees no records until that ID is restored.
5. Logout before switching roles. Unauthenticated requests redirect to login; forbidden role requests are denied.

New students receive a sample annual fee of INR 12,000 and paid amount 0. Fee and teacher pages are read-only. Deleting a student also deletes their attendance, marks and fees. Sample data includes three students, three teachers, attendance and results.

## Result rules

Total = English + Mathematics + Science (maximum 300).
Percentage = total / 300 × 100. A student passes only if **every subject is at least 35**.

| Percentage (when passed) | Grade |
| --- | --- |
| 90 or above | A+ |
| 80–below 90 | A |
| 70–below 80 | B |
| 60–below 70 | C |
| 50–below 60 | D |
| Below 50 | E |
| Any subject below 35 | F (Fail) |

Total Classes counts distinct class values in student records, not sections.

## Files and viva explanation

- `Main.java`: creates the service and starts the local server.
- `Student.java`: stores a student's seven fields using private fields, a constructor and getters (encapsulation).
- `Teacher.java`: represents a sample teacher.
- `Attendance.java`: represents one student's attendance on one date.
- `SchoolService.java`: manages ArrayLists, validates student records, performs CRUD and calculates marks. Small nested `ExamResult` and `Fee` classes keep the folder simple.
- `SchoolWebServer.java`: handles GET pages and POST forms, authenticates users, checks roles and creates HTML strings. It safely escapes dynamic HTML, uses session cookies and checks a per-session token on changing forms.
- `public/style.css`: styles the login, sidebar, forms, cards and tables.

For a viva: “The browser sends an HTML form to Java's HTTP server. Java checks the user's session and role, validates the values, and updates objects in an ArrayList. Java then returns an HTML page. There is no database, so stopping the server clears all changes.”

OOP concepts: objects represent records; constructors initialise them; private fields and getters provide encapsulation; service methods implement operations; conditional statements determine roles and grades; exception handling reports invalid input. Student updates replace an immutable student object in the list.

## VS Code and Eclipse

**VS Code:** install a JDK and Java support, open this folder, and use the terminal commands above. No build extension is required.

**Eclipse:** create a Java Project with JDK 17+, uncheck “Create module-info.java”, copy these six source files into its `src` folder and copy `public` into the project root. Run `Main` as a Java Application. In Run Configurations, set the working directory to the project root (the folder containing `public`). Then open Chrome at the local URL.

For compatibility, sources are compiled with `--release 17`, even when the installed JDK is newer.
