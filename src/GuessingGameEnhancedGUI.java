import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.Timer;

public class GuessingGameEnhancedGUI extends JFrame {
    // UI components
    private final JComboBox<String> difficultyCombo = new JComboBox<>(new String[] {"Easy (1-50)", "Medium (1-100)", "Hard (1-500)"});
    private final JLabel promptLabel = new JLabel("Enter your guess:");
    private final JTextField guessField = new JTextField(8);
    private final JButton guessButton = new JButton("Guess");
    private final JButton newGameButton = new JButton("New Game");
    private final JButton leaderboardButton = new JButton("Leaderboard");
    private final JLabel feedbackLabel = new JLabel("Choose a difficulty and start!");
    private final JLabel attemptsLabel = new JLabel("Attempts: 0");
    private final JProgressBar proximityBar = new JProgressBar(0, 100);

    // Game state
    private int secret;
    private int attempts;
    private int maxAttempts;
    private int rangeMax;
    private boolean gameOver;
    private final Random random = new Random();

    // High score file
    private final Path highScorePath = Paths.get("highscores.txt"); // created in working dir

    public GuessingGameEnhancedGUI() {
        super("Number Guessing Game — Enhanced");
        initUI();
        pack();
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);
        startNewGame(); // default start
    }

    private void initUI() {
        JPanel top = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
        top.add(new JLabel("Difficulty:"));
        top.add(difficultyCombo);
        top.add(newGameButton);
        top.add(leaderboardButton);

        JPanel center = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
        center.add(promptLabel);
        center.add(guessField);
        center.add(guessButton);

        JPanel info = new JPanel(new BorderLayout(8, 8));
        feedbackLabel.setHorizontalAlignment(SwingConstants.CENTER);
        feedbackLabel.setBorder(new EmptyBorder(6, 6, 6, 6));
        attemptsLabel.setHorizontalAlignment(SwingConstants.LEFT);
        proximityBar.setStringPainted(true);
        proximityBar.setPreferredSize(new Dimension(300, 20));

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
        bottom.add(attemptsLabel);
        bottom.add(proximityBar);

        setLayout(new BorderLayout(8, 8));
        add(top, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(feedbackLabel, BorderLayout.SOUTH);
        add(bottom, BorderLayout.EAST);
        add(info, BorderLayout.WEST); // placeholder to keep spacing

        // Actions
        guessButton.addActionListener(e -> processGuess());
        guessField.addActionListener(e -> processGuess());
        newGameButton.addActionListener(e -> confirmAndReset());
        leaderboardButton.addActionListener(e -> showLeaderboardDialog());
        difficultyCombo.addActionListener(e -> startNewGame()); // change difficulty -> new game

        // Key binding: Esc clears input
        guessField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "clear");
        guessField.getActionMap().put("clear", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { guessField.setText(""); }
        });
    }

    private void startNewGame() {
        String difficulty = (String) difficultyCombo.getSelectedItem();
        if (difficulty == null) difficulty = "Medium (1-100)";

        switch (difficulty) {
            case "Easy (1-50)" -> { rangeMax = 50; maxAttempts = 10; }
            case "Hard (1-500)" -> { rangeMax = 500; maxAttempts = 6; }
            default -> { rangeMax = 100; maxAttempts = 8; } // Medium default
        }

        secret = random.nextInt(rangeMax) + 1;
        attempts = 0;
        gameOver = false;
        attemptsLabel.setText("Attempts: 0 / " + maxAttempts);
        feedbackLabel.setText("New game started (" + difficulty + "). Good luck!");
        feedbackLabel.setBackground(null);
        feedbackLabel.setOpaque(false);
        proximityBar.setValue(0);
        proximityBar.setString("Proximity");
        guessField.setText("");
        guessField.requestFocusInWindow();
        guessButton.setEnabled(true);
    }

    private void confirmAndReset() {
        int option = JOptionPane.showConfirmDialog(this,
                "Start a new game? Your current progress will be lost.",
                "Confirm New Game",
                JOptionPane.YES_NO_OPTION);
        if (option == JOptionPane.YES_OPTION) {
            startNewGame();
        }
    }

    private void processGuess() {
        if (gameOver) {
            feedbackLabel.setText("Game over. Start a new game.");
            return;
        }

        String text = guessField.getText().trim();
        int guess;
        try {
            guess = Integer.parseInt(text);
        } catch (NumberFormatException ex) {
            flashFeedback("Enter a valid integer.", Color.ORANGE, 600);
            return;
        }

        if (guess < 1 || guess > rangeMax) {
            flashFeedback("Guess must be between 1 and " + rangeMax + ".", Color.ORANGE, 800);
            return;
        }

        attempts++;
        attemptsLabel.setText("Attempts: " + attempts + " / " + maxAttempts);
        updateProximityBar(guess);

        if (guess == secret) {
            handleWin();
        } else {
            if (guess < secret) {
                flashFeedback("Too low — try a larger number.", Color.PINK, 400);
            } else {
                flashFeedback("Too high — try a smaller number.", Color.PINK, 400);
            }
            if (attempts >= maxAttempts) {
                handleGameOver();
            }
        }

        guessField.selectAll();
        guessField.requestFocusInWindow();
    }

    private void handleWin() {
        gameOver = true;
        guessButton.setEnabled(false);
        flashFeedback("Correct! The number was " + secret + ". You took " + attempts + " attempts.", Color.GREEN, 1200);
        // Save high score
        String name = promptForName();
        if (name != null && !name.isBlank()) {
            saveHighScore(name.trim(), attempts, (String) difficultyCombo.getSelectedItem());
        }
    }

    private void handleGameOver() {
        gameOver = true;
        guessButton.setEnabled(false);
        flashFeedback("Game over! The number was " + secret + ".", Color.RED, 1500);
        // show message
        JOptionPane.showMessageDialog(this, "Game over! The secret number was " + secret + ".",
                "Game Over", JOptionPane.INFORMATION_MESSAGE);
    }

    private void updateProximityBar(int guess) {
        int distance = Math.abs(guess - secret);
        int maxDistance = rangeMax - 1; // worst case distance
        int percent = 100 - (int) Math.round((distance * 100.0) / maxDistance); // closer -> higher percent
        if (percent < 0) percent = 0;
        proximityBar.setValue(percent);
        proximityBar.setString(percent + "% close");
    }

    // simple label flash animation using Timer
    private void flashFeedback(String message, Color color, int durationMs) {
        feedbackLabel.setText(message);
        Color origBg = feedbackLabel.getBackground();
        boolean hadOpaque = feedbackLabel.isOpaque();
        feedbackLabel.setOpaque(true);
        feedbackLabel.setBackground(color);
        // use a Swing Timer to restore background after duration
        new Timer(durationMs, e -> {
            feedbackLabel.setBackground(origBg);
            feedbackLabel.setOpaque(hadOpaque);
            ((Timer)e.getSource()).stop();
        }).start();
    }

    private String promptForName() {
        return JOptionPane.showInputDialog(this,
                "You made it into the leaderboard! Enter your name:",
                "Save High Score",
                JOptionPane.PLAIN_MESSAGE);
    }

    private void saveHighScore(String name, int attempts, String difficulty) {
        try {
            // ensure file exists
            if (!Files.exists(highScorePath)) {
                Files.createFile(highScorePath);
            }
            // Format: difficulty|name|attempts|timestamp
            String line = String.join("|", difficulty, name.replace("|", " "), String.valueOf(attempts), String.valueOf(Instant.now().toEpochMilli()));
            Files.writeString(highScorePath, line + System.lineSeparator(), StandardOpenOption.APPEND);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Failed to save high score: " + ex.getMessage(), "I/O Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showLeaderboardDialog() {
        List<ScoreEntry> entries = readHighScores();
        if (entries.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No high scores yet — be the first to win!", "Leaderboard", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        // Sort by attempts ascending, then by timestamp
        entries.sort(Comparator.comparingInt((ScoreEntry e) -> e.attempts).thenComparingLong(e -> e.timestamp));

        StringBuilder sb = new StringBuilder();
        sb.append("Top scores (fewest attempts):\n\n");
        int limit = Math.min(10, entries.size());
        for (int i = 0; i < limit; i++) {
            ScoreEntry e = entries.get(i);
            sb.append(String.format("%d. %s — %s — %d attempts\n", i+1, e.name, e.difficulty, e.attempts));
        }

        JTextArea area = new JTextArea(sb.toString());
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JOptionPane.showMessageDialog(this, new JScrollPane(area), "Leaderboard", JOptionPane.INFORMATION_MESSAGE);
    }

    private List<ScoreEntry> readHighScores() {
        if (!Files.exists(highScorePath)) return Collections.emptyList();
        try {
            return Files.readAllLines(highScorePath).stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(this::parseScoreLine)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Failed to read high scores: " + ex.getMessage(), "I/O Error", JOptionPane.ERROR_MESSAGE);
            return Collections.emptyList();
        }
    }

    private ScoreEntry parseScoreLine(String line) {
        // difficulty|name|attempts|timestamp
        String[] parts = line.split("\\|");
        if (parts.length < 4) return null;
        try {
            String difficulty = parts[0];
            String name = parts[1];
            int attempts = Integer.parseInt(parts[2]);
            long ts = Long.parseLong(parts[3]);
            return new ScoreEntry(difficulty, name, attempts, ts);
        } catch (Exception e) {
            return null;
        }
    }

    private static class ScoreEntry {
        String difficulty;
        String name;
        int attempts;
        long timestamp;
        ScoreEntry(String d, String n, int a, long t) { difficulty = d; name = n; attempts = a; timestamp = t; }
    }

    public static void main(String[] args) {
        // Use system look and feel for nicer UI
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> {
            var gui = new GuessingGameEnhancedGUI();
            gui.setVisible(true);
        });
    }
}
