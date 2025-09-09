package org.example.toeicmarksheet;

import javafx.application.Platform;
import javafx.embed.swing.JFXPanel;
import javafx.scene.Scene;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.File;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * A Desktop App for TOEIC Marksheets using Java 17, Swing, and JavaFX.
 * This single-file application provides functionality to take a practice test,
 * grade it, save the results to a simulated Firebase backend, and view
 * historical results on a graph.
 */
public class Main extends JFrame {

    // --- Data Model ---

    /**
     * A simple record to hold the results of a single TOEIC test.
     */
    private record TestResult(Date date, int listeningScore, int readingScore) {
        public int totalScore() {
            return listeningScore + readingScore;
        }

        public String formattedDate() {
            return new SimpleDateFormat("yyyy-MM-dd").format(date);
        }
    }

    // --- UI Components ---
    private final JFXPanel chartFxPanel = new JFXPanel();
    private final JLabel audioFileLabel = createStatusLabel("No audio file selected");
    private final JLabel questionsFileLabel = createStatusLabel("No questions file selected");
    private final JLabel answersFileLabel = createStatusLabel("No answer key selected");
    private final JTextArea listeningAnswersArea = new JTextArea(15, 15);
    private final JTextArea readingAnswersArea = new JTextArea(15, 15);

    // --- File Paths ---
    private File audioFile;
    private File questionsFile;
    private File answerKeyFile;

    // --- Mock Database ---
    // In a real application, this would be replaced with a connection to Firebase Firestore.
    private final List<TestResult> mockDatabase = new ArrayList<>();

    public Main() {
        // Initialize mock data for the graph
        initializeMockData();
        // Set up the main application window
        initUI();
    }

    /**
     * Sets up the main JFrame and its components.
     */
    private void initUI() {
        setTitle("TOEIC Marksheet Manager");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.addTab("New Test", createTestPanel());
        tabbedPane.addTab("Results History", createResultsPanel());

        add(tabbedPane, BorderLayout.CENTER);

        setSize(800, 600);
        setLocationRelativeTo(null); // Center the window
    }

    /**
     * Creates the main panel for uploading files and entering answers.
     *
     * @return A JPanel for the "New Test" tab.
     */
    private JPanel createTestPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(new EmptyBorder(10, 10, 10, 10));

        // Panel for file selection buttons
        JPanel fileSelectionPanel = new JPanel(new GridLayout(3, 3, 5, 5));
        fileSelectionPanel.setBorder(BorderFactory.createTitledBorder("1. Upload Test Files"));

        fileSelectionPanel.add(new JLabel("Listening Audio (MP3):"));
        fileSelectionPanel.add(createBrowseButton(f -> {
            audioFile = f;
            audioFileLabel.setText(f.getName());
        }));
        fileSelectionPanel.add(audioFileLabel);

        fileSelectionPanel.add(new JLabel("Questions (PDF/TXT):"));
        fileSelectionPanel.add(createBrowseButton(f -> {
            questionsFile = f;
            questionsFileLabel.setText(f.getName());
        }));
        fileSelectionPanel.add(questionsFileLabel);

        fileSelectionPanel.add(new JLabel("Answer Key (TXT):"));
        fileSelectionPanel.add(createBrowseButton(f -> {
            answerKeyFile = f;
            answersFileLabel.setText(f.getName());
        }));
        fileSelectionPanel.add(answersFileLabel);

        // Panel for answer input areas
        JPanel answerInputPanel = new JPanel(new GridLayout(1, 2, 10, 0));
        answerInputPanel.setBorder(BorderFactory.createTitledBorder("2. Enter Your Answers"));

        answerInputPanel.add(createAnswerSection("Listening Answers (1-100)", listeningAnswersArea));
        answerInputPanel.add(createAnswerSection("Reading Answers (101-200)", readingAnswersArea));

        // Panel for the submit button
        JPanel submissionPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        JButton submitButton = new JButton("Grade and Save Results");
        submitButton.addActionListener(e -> gradeAndSave());
        submissionPanel.add(submitButton);

        mainPanel.add(fileSelectionPanel, BorderLayout.NORTH);
        mainPanel.add(answerInputPanel, BorderLayout.CENTER);
        mainPanel.add(submissionPanel, BorderLayout.SOUTH);

        return mainPanel;
    }

    /**
     * Creates the panel that will display the results graph.
     *
     * @return A JPanel for the "Results History" tab.
     */
    private JPanel createResultsPanel() {
        JPanel resultsPanel = new JPanel(new BorderLayout());
        resultsPanel.add(chartFxPanel, BorderLayout.CENTER);

        // Use Platform.runLater to ensure JavaFX components are initialized on the JavaFX Application Thread.
        Platform.runLater(this::initChart);

        return resultsPanel;
    }

    /**
     * Initializes the JavaFX LineChart and populates it with data.
     */
    private void initChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Test Date");

        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Score");

        LineChart<String, Number> lineChart = new LineChart<>(xAxis, yAxis);
        lineChart.setTitle("TOEIC Score Progress");

        // Fetch data and update the chart
        updateChart(lineChart);

        Scene scene = new Scene(lineChart);
        chartFxPanel.setScene(scene);
    }

    /**
     * Fetches results and populates the line chart with three series:
     * Listening, Reading, and Total scores.
     *
     * @param lineChart The chart to populate.
     */
    private void updateChart(LineChart<String, Number> lineChart) {
        lineChart.getData().clear();
        List<TestResult> results = fetchResultsFromFirebase();

        XYChart.Series<String, Number> listeningSeries = new XYChart.Series<>();
        listeningSeries.setName("Listening Score");

        XYChart.Series<String, Number> readingSeries = new XYChart.Series<>();
        readingSeries.setName("Reading Score");

        XYChart.Series<String, Number> totalSeries = new XYChart.Series<>();
        totalSeries.setName("Total Score");

        for (TestResult result : results) {
            String date = result.formattedDate();
            listeningSeries.getData().add(new XYChart.Data<>(date, result.listeningScore()));
            readingSeries.getData().add(new XYChart.Data<>(date, result.readingScore()));
            totalSeries.getData().add(new XYChart.Data<>(date, result.totalScore()));
        }

        lineChart.getData().addAll(listeningSeries, readingSeries, totalSeries);
    }


    /**
     * Handles the logic for grading the user's answers against the answer key.
     */
    private void gradeAndSave() {
        if (answerKeyFile == null) {
            JOptionPane.showMessageDialog(this, "Please select an answer key file.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        try {
            List<String> correctAnswers = Files.readAllLines(answerKeyFile.toPath());
            List<String> userListening = parseAnswers(listeningAnswersArea.getText(), 100);
            List<String> userReading = parseAnswers(readingAnswersArea.getText(), 100);

            int listeningCorrect = calculateCorrect(userListening, correctAnswers.subList(0, 100));
            int readingCorrect = calculateCorrect(userReading, correctAnswers.subList(100, 200));

            // A simplified TOEIC scoring model. Real conversion charts are more complex.
            int listeningScore = Math.min(495, listeningCorrect * 5);
            int readingScore = Math.min(495, readingCorrect * 5);

            TestResult result = new TestResult(new Date(), listeningScore, readingScore);
            saveResultToFirebase(result);

            String summary = String.format(
                    "Grading Complete!\n\nListening: %d / 100 correct -> Score: %d\nReading: %d / 100 correct -> Score: %d\n\nTotal Score: %d",
                    listeningCorrect, listeningScore, readingCorrect, readingScore, result.totalScore()
            );
            JOptionPane.showMessageDialog(this, summary, "Results", JOptionPane.INFORMATION_MESSAGE);

            // Refresh the chart with the new data
            Platform.runLater(this::initChart);

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error grading test: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // --- Helper Methods ---

    /**
     * Creates a styled JLabel for file status.
     *
     * @param text The initial text for the label.
     * @return A configured JLabel.
     */
    private JLabel createStatusLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", Font.ITALIC, 12));
        label.setForeground(Color.GRAY);
        return label;
    }

    /**
     * Creates a browse button with a file chooser.
     *
     * @param onFileSelected A callback to handle the selected file.
     * @return A configured JButton.
     */
    private JButton createBrowseButton(java.util.function.Consumer<File> onFileSelected) {
        JButton button = new JButton("Browse...");
        button.addActionListener(e -> {
            JFileChooser fileChooser = new JFileChooser();
            int result = fileChooser.showOpenDialog(this);
            if (result == JFileChooser.APPROVE_OPTION) {
                onFileSelected.accept(fileChooser.getSelectedFile());
            }
        });
        return button;
    }

    /**
     * Creates a JScrollPane containing a JTextArea for answer input.
     *
     * @param title    The title for the section's border.
     * @param textArea The JTextArea to wrap.
     * @return A configured JScrollPane.
     */
    private JScrollPane createAnswerSection(String title, JTextArea textArea) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder(title));
        textArea.setToolTipText("Enter answers, one per line (e.g., A, B, C, D)");
        panel.add(new JScrollPane(textArea), BorderLayout.CENTER);
        return new JScrollPane(panel);
    }

    /**
     * Parses the text from a JTextArea into a list of answers.
     *
     * @param text          The raw text from the text area.
     * @param expectedCount The number of answers to expect.
     * @return A list of strings representing the answers.
     */
    private List<String> parseAnswers(String text, int expectedCount) {
        List<String> answers = List.of(text.trim().toUpperCase().split("\\s+"));
        if (answers.size() < expectedCount) {
            // Pad with empty strings if user didn't answer all questions
            List<String> padded = new ArrayList<>(answers);
            while (padded.size() < expectedCount) {
                padded.add("");
            }
            return padded;
        }
        return answers.stream().limit(expectedCount).collect(Collectors.toList());
    }

    /**
     * Compares user answers to the correct answers and returns the count of matches.
     *
     * @param userAnswers    List of user's answers.
     * @param correctAnswers List of correct answers.
     * @return The number of correct answers.
     */
    private int calculateCorrect(List<String> userAnswers, List<String> correctAnswers) {
        return (int) IntStream.range(0, Math.min(userAnswers.size(), correctAnswers.size()))
                .filter(i -> userAnswers.get(i).equalsIgnoreCase(correctAnswers.get(i).trim()))
                .count();
    }

    // --- Firebase Simulation ---

    /**
     * SIMULATION: Saves a test result to the mock database.
     * In a real app, this would use the Firebase SDK to write to Firestore.
     *
     * @param result The TestResult object to save.
     */
    private void saveResultToFirebase(TestResult result) {
        System.out.println("Saving to Firebase: " + result);
        // --- FIREBASE INTEGRATION POINT ---
        // Example with Firestore SDK (pseudo-code):
        // db.collection("results").add(result)
        //   .addOnSuccessListener(docRef -> System.out.println("DocumentSnapshot added with ID: " + docRef.getId()))
        //   .addOnFailureListener(e -> System.err.println("Error adding document: " + e));
        mockDatabase.add(result);
        System.out.println("Save successful.");
    }

    /**
     * SIMULATION: Fetches all test results from the mock database.
     * In a real app, this would use the Firebase SDK to read from a Firestore collection.
     *
     * @return A list of TestResult objects.
     */
    private List<TestResult> fetchResultsFromFirebase() {
        System.out.println("Fetching results from Firebase...");
        // --- FIREBASE INTEGRATION POINT ---
        // Example with Firestore SDK (pseudo-code):
        // db.collection("results").orderBy("date").get()
        //   .addOnCompleteListener(task -> {
        //      if (task.isSuccessful()) {
        //          List<TestResult> results = task.getResult().toObjects(TestResult.class);
        //          // update UI with results
        //      } else {
        //          System.err.println("Error getting documents: " + task.getException());
        //      }
        //   });

        // Return a sorted copy of the mock data
        mockDatabase.sort((r1, r2) -> r1.date().compareTo(r2.date()));
        System.out.println("Fetched " + mockDatabase.size() + " results.");
        return new ArrayList<>(mockDatabase);
    }

    /**
     * Populates the mock database with some initial data for demonstration.
     */
    private void initializeMockData() {
        try {
            mockDatabase.add(new TestResult(new SimpleDateFormat("yyyy-MM-dd").parse("2023-10-01"), 350, 320));
            mockDatabase.add(new TestResult(new SimpleDateFormat("yyyy-MM-dd").parse("2023-11-15"), 380, 355));
            mockDatabase.add(new TestResult(new SimpleDateFormat("yyyy-MM-dd").parse("2023-12-20"), 375, 380));
            mockDatabase.add(new TestResult(new SimpleDateFormat("yyyy-MM-dd").parse("2024-01-30"), 410, 400));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    /**
     * The main entry point for the application.
     *
     * @param args Command line arguments (not used).
     */
    public static void main(String[] args) {
        // Ensure the Swing GUI is created on the Event Dispatch Thread
        SwingUtilities.invokeLater(() -> {
            Main app = new Main();
            app.setVisible(true);
        });
    }
}
