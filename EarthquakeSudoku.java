import java.awt.*;
import java.awt.event.*;
import java.util.Arrays;
import java.util.Random;
import java.util.prefs.Preferences;
import javax.swing.*;

public class EarthquakeSudoku extends JPanel
        implements ActionListener, MouseListener, MouseMotionListener, KeyListener {

    static final Color YELLOW = new Color(0xFFFFAF), GOLD = new Color(0xFFD787), ROSE = new Color(0xFFAFAF),
            KHAKI = new Color(0xD7D7AF), CREAM = new Color(0xFFFFD7), INK = new Color(0x2B2B1F),
            LIGHT_BLUE = new Color(0xD6E8FF), SAME_BLUE = new Color(0x9CCBFF), SKY = new Color(0x5FA8FF),
            GREEN = new Color(0x008A2E), BRIGHT_GOLD = new Color(0xFFC94D), FLASH_RED = new Color(0xFFA0A0),
            WRONG_RED = new Color(0xB00000);

    static final int WRONG_MS = 700, RIGHT_MS = 1000, QUAKE_MS = 1000, FLASH_MS = 150, WIN_MS = 300;
    static final int[] CLUES = {45, 36, 28}, HINTS = {3, 2, 1};
    static final int FRONT = 0, LEVEL = 1, HELP = 2, PLAY = 3, SCORES = 4, NAME = 5;
    static final String[] LEVEL_NAMES = {"Easy", "Medium", "Hard"};
    static final int CELL = 34, GRID_X = 60, PLAY_GRID_Y = 160;

    static final String[] NAME_COMMENTS = {
        "Nice name, {n}! parang pang aso.", "{n}? Love it. Ready to flex that empty brain?",
        "Ooh, {n}. That sounds like a winner.", "{n}... suspiciously smart name.",
        "Let {n} cook!", "{n}?! That name's sus.",
        "Welcome, {n}. Try not to panic, it's organic.", "A name like {n} deserves a high score.",
    };
    static final String[] WRONG_COMMENTS = {
        "Brain buffering... please wait.", "T1 2 3 go, kanya-kanya na",
        "wkwkwkwkkwkwk", "Confidence 100, accuracy 0.",
        "That guess had zero research.","Yis, galing mali mali.", "Slower than EDSA traffic, {n}.", "What haffen vella?",
    };
    static final String[] LOSE_COMMENTS = {
        "Game over, {n}. Plot twist: you lost.", "Even the earthquake felt bad for you.",
        "You got ghosted by the right answers.", "ANG LALA 😆",
        "That was a masterpiece of mistakes.",
    };
    static final String[] WIN_COMMENTS = {
        "You're the GOAT, {n}!", "Absolute cinema!✋😮‍💨🤚", "Top of the class, {n}!",
        "Valedictorian energy, {n}!", "Big brain moment, {n}. Respect!",
        "Where's your medal, {n}?", "Honor student vibes, {n}!", "Nobody does it like you, {n}!"
    };
    static final String[] HELP_LINES = {
        "Fill the board so every row,", "column and 3x3 box has the", "numbers 1-9.", "",
        "CONTROLS", "Click a cell, then click a", "number (or press 1-9). Or",
        "click a number first, then", "click the cells.", "Press H for a hint.", "",
        "Each star is a life.", "Wrong answer = -1 star."
    };

    Random rng = new Random();
    Preferences prefs = Preferences.userNodeForPackage(EarthquakeSudoku.class);
    int[][] grid = new int[9][9], solution = new int[9][9], topScores = new int[3][5];
    boolean[][] given = new boolean[9][9], goldCells = new boolean[9][9];
    String[][] topNames = new String[3][5];

    int screen, backScreen, level, lives, hints, streak, score, armed, state;
    int selRow = -1, selCol = -1, hoverItem = -1, highScore, fbType, fbRow = -1, fbCol = -1, fbNum, winRow;
    boolean menuOpen, recorded = true, cursorOn = true, flashOn, ending;
    long quakeUntil;
    String msg1 = "", msg2 = "", endComment = "", name = "", comment = "", nameNote = "";

    Timer shakeTimer = new Timer(25, this), feedbackTimer = new Timer(RIGHT_MS, this),
          flashTimer = new Timer(FLASH_MS, this), winTimer = new Timer(WIN_MS, this),
          cursorTimer = new Timer(500, this);

    public EarthquakeSudoku() {
        setPreferredSize(new Dimension(427, 571));
        setBackground(CREAM);
        setFocusable(true);
        addMouseListener(this); addMouseMotionListener(this); addKeyListener(this);
        feedbackTimer.setRepeats(false);
        cursorTimer.start();
        loadScores();
        screen = NAME;
    }

    boolean isQuaking() { return System.currentTimeMillis() < quakeUntil; }
    boolean isBusy() { return ending || winTimer.isRunning(); }
    boolean insideRect(int x, int y, int l, int t, int w, int h) { return x >= l && x < l + w && y >= t && y < t + h; }
    String pickComment(String[] list) { return list[rng.nextInt(list.length)].replace("{n}", name); }
    int pickedNumber() { return (selRow >= 0 && grid[selRow][selCol] != 0) ? grid[selRow][selCol] : armed; }
    boolean related(int r, int c, int r2, int c2) { return r == r2 || c == c2 || (r / 3 == r2 / 3 && c / 3 == c2 / 3); }

    public void actionPerformed(ActionEvent e) {
        Object s = e.getSource();
        if (s == shakeTimer) { if (!isQuaking()) shakeTimer.stop(); repaint(); }
        else if (s == feedbackTimer) endFeedback();
        else if (s == flashTimer) { flashOn = !flashOn; repaint(); }
        else if (s == winTimer) winStep();
        else if (s == cursorTimer) { cursorOn = !cursorOn; if (screen == NAME) repaint(); }
    }

    String[] getItems() {
        if (menuOpen) return new String[]{"Hint (" + hints + " left)", "New game", "How to play", "Main menu", "Close"};
        if (screen == FRONT) return new String[]{"Start game", "High scores", "How to play?", "Quit"};
        if (screen == LEVEL) return new String[]{"Easy", "Medium", "Hard", "Back"};
        if (screen == NAME) return new String[]{comment.isEmpty() ? "Enter" : "OK"};
        return (screen == HELP || screen == SCORES) ? new String[]{"Back"} : new String[0];
    }

    int itemX() { return menuOpen ? 98 : 66; }
    int itemWidth() { return menuOpen ? 231 : 270; }
    int itemY(int i) { return menuOpen ? 205 + i * 38 : screen == FRONT ? 435 + i * 37 : screen == LEVEL ? 432 + i * 36 : 535; }
    int itemAt(int x, int y) {
        String[] items = getItems();
        for (int i = 0; i < items.length; i++) if (insideRect(x, y, itemX(), itemY(i) - 16, itemWidth(), 32)) return i;
        return -1;
    }

    public void mousePressed(MouseEvent e) { handleClick(e.getX(), e.getY()); }
    public void mouseMoved(MouseEvent e) { hoverItem = itemAt(e.getX(), e.getY()); repaint(); }
    public void mouseClicked(MouseEvent e) {} public void mouseReleased(MouseEvent e) {}
    public void mouseEntered(MouseEvent e) {} public void mouseExited(MouseEvent e) {} public void mouseDragged(MouseEvent e) {}

    void handleClick(int x, int y) {
        requestFocusInWindow();
        int item = itemAt(x, y);
        if (menuOpen) {
            menuOpen = false;
            if (item == 0) useHint(); else if (item == 1) openScreen(LEVEL); else if (item == 2) openScreen(HELP);
            else if (item == 3) goToName(); else if (item == 4) closeGame();
        } else if (screen == FRONT) {
            if (item == 0) openScreen(LEVEL); else if (item == 1) openScreen(SCORES);
            else if (item == 2) openScreen(HELP); else if (item == 3) System.exit(0);
        } else if (screen == NAME) { if (item == 0) confirmName(); }
        else if (screen != PLAY) {
            if (screen == LEVEL && item >= 0 && item < 3) startGame(item); else if (item >= 0) showScreen(backScreen);
        } else if (state != 0) showScreen(FRONT);
        else if (insideRect(x, y, 336, 44, 40, 40)) menuOpen = true;
        else if (isBusy()) {}
        else if (insideRect(x, y, GRID_X, PLAY_GRID_Y, 9 * CELL, 9 * CELL)) {
            selRow = (y - PLAY_GRID_Y) / CELL; selCol = (x - GRID_X) / CELL;
            if (armed != 0 && grid[selRow][selCol] == 0) place(armed);
        } else for (int n = 1; n <= 9; n++) if (insideRect(x, y, 16 + n * 36, 492, 30, 34)) pressNumber(n);
        repaint();
    }

    public void keyPressed(KeyEvent e) {
        int code = e.getKeyCode(), number = e.getKeyChar() - '0';
        if (screen == NAME) { if (code == KeyEvent.VK_ENTER) confirmName(); }
        else if (code == KeyEvent.VK_ESCAPE) { if (menuOpen) menuOpen = false; else showScreen(screen == PLAY ? FRONT : backScreen); }
        else if (screen != PLAY || menuOpen || state != 0 || isBusy()) return;
        else if (number >= 1 && number <= 9) pressNumber(number);
        else if (code == KeyEvent.VK_H) useHint();
        else {
            if (code == KeyEvent.VK_UP) selRow--; if (code == KeyEvent.VK_DOWN) selRow++;
            if (code == KeyEvent.VK_LEFT) selCol--; if (code == KeyEvent.VK_RIGHT) selCol++;
            selRow = Math.max(0, Math.min(8, selRow)); selCol = Math.max(0, Math.min(8, selCol));
        }
        repaint();
    }

    public void keyTyped(KeyEvent e) {
        if (screen != NAME || !comment.isEmpty()) return;
        char ch = e.getKeyChar();
        if (ch == '\b' && !name.isEmpty()) name = name.substring(0, name.length() - 1);
        else if (ch >= 32 && ch != 127 && name.length() < 12) name += ch;
        nameNote = ""; repaint();
    }
    public void keyReleased(KeyEvent e) {}

    void showScreen(int next) { if (next == FRONT && screen == PLAY) recordScore(); screen = next; menuOpen = false; hoverItem = -1; repaint(); }
    void openScreen(int next) { backScreen = screen; showScreen(next); }
    void goToName() { recordScore(); name = comment = nameNote = ""; showScreen(NAME); }
    void closeGame() { recordScore(); System.exit(0); }

    void confirmName() {
        if (!comment.isEmpty()) { showScreen(FRONT); return; }
        String typed = name.trim();
        if (typed.isEmpty()) { nameNote = "Type your name first!"; return; }
        name = typed; comment = pickComment(NAME_COMMENTS);
    }

    void startGame(int chosenLevel) {
        recordScore(); level = chosenLevel; makePuzzle(CLUES[level]);
        lives = 3; hints = HINTS[level]; streak = score = state = armed = winRow = 0;
        quakeUntil = 0; ending = false; recorded = false; highScore = topScores[level][0]; selRow = selCol = -1;
        feedbackTimer.stop(); flashTimer.stop(); winTimer.stop(); shakeTimer.stop(); clearFeedback();
        msg1 = "Good luck!"; msg2 = endComment = ""; showScreen(PLAY);
    }

    void pressNumber(int number) {
        if (selRow >= 0 && grid[selRow][selCol] == 0) place(number);
        else { armed = (armed == number) ? 0 : number; selRow = selCol = -1; }
    }

    void place(int number) {
        int r = selRow, c = selCol; selRow = selCol = -1;
        if (solution[r][c] == number) {
            applyCorrect(r, c, number, "+" + (10 * (streak + 1)) + (streak + 1 > 1 ? "  x" + (streak + 1) + " combo!" : ""));
        } else {
            startFeedback(r, c, number, WRONG_MS); fbType = 2; streak = 0; lives--;
            msg1 = "Wrong! -1 star"; msg2 = pickComment(WRONG_COMMENTS); flashOn = true; flashTimer.restart();
            if (lives == 0) ending = true;
        }
        if (!ending) quake();
    }

    void applyCorrect(int r, int c, int number, String label) {
        startFeedback(r, c, number, RIGHT_MS); grid[r][c] = number; fbType = 1; streak++;
        addScore(10 * streak); msg1 = label; msg2 = ""; markCompleted(r, c);
        if (isSolved()) ending = true;
    }

    boolean isSolved() {
        for (int r = 0; r < 9; r++) for (int c = 0; c < 9; c++) if (grid[r][c] != solution[r][c]) return false;
        return true;
    }

    void useHint() {
        if (isBusy()) return;
        if (hints == 0) { msg1 = "No hints left!"; return; }
        for (int idx : randomOrder(81)) {
            int r = idx / 9, c = idx % 9;
            if (grid[r][c] == 0) { hints--; applyCorrect(r, c, solution[r][c], "Hint!"); return; }
        }
    }

    void startFeedback(int r, int c, int number, int ms) {
        flashTimer.stop(); clearFeedback(); fbRow = r; fbCol = c; fbNum = number;
        feedbackTimer.setInitialDelay(ms); feedbackTimer.setDelay(ms); feedbackTimer.restart();
    }

    void clearFeedback() { fbType = 0; fbRow = fbCol = -1; for (boolean[] row : goldCells) Arrays.fill(row, false); }

    void endFeedback() {
        flashTimer.stop(); clearFeedback();
        if (lives == 0) { state = 2; endComment = pickComment(LOSE_COMMENTS); recordScore(); }
        else if (ending) { addScore(lives * 50); winRow = 1; winTimer.start(); }
        repaint();
    }

    void markCompleted(int r, int c) {
        boolean rowDone = true, colDone = true, boxDone = true;
        int br = r / 3 * 3, bc = c / 3 * 3;
        for (int i = 0; i < 9; i++) {
            if (grid[r][i] == 0) rowDone = false;
            if (grid[i][c] == 0) colDone = false;
            if (grid[br + i / 3][bc + i % 3] == 0) boxDone = false;
        }
        for (int i = 0; i < 9; i++) {
            if (rowDone) goldCells[r][i] = true;
            if (colDone) goldCells[i][c] = true;
            if (boxDone) goldCells[br + i / 3][bc + i % 3] = true;
        }
    }

    void winStep() {
        if (++winRow >= 9) { winTimer.stop(); state = 1; endComment = pickComment(WIN_COMMENTS); recordScore(); }
        repaint();
    }

    void quake() {
        for (int p = 0; p < 3; p++) { rotate3(p * 3, 1, true); rotate3(p * 3, 1, false); }
        rotate3(0, 3, true); rotate3(0, 3, false);
        quakeUntil = System.currentTimeMillis() + QUAKE_MS; shakeTimer.restart();
    }

    void rotate3(int base, int unit, boolean rows) {
        int[] order = rng.nextBoolean() ? new int[]{0, 1, 1, 2} : new int[]{1, 2, 0, 1};
        for (int i = 0; i < 4; i += 2) for (int k = 0; k < unit; k++) {
            int a = base + order[i] * unit + k, b = base + order[i + 1] * unit + k;
            if (rows) swapRows(a, b); else swapCols(a, b);
        }
    }

    void swapRows(int a, int b) {
        int[] tn = grid[a]; grid[a] = grid[b]; grid[b] = tn; tn = solution[a]; solution[a] = solution[b]; solution[b] = tn;
        boolean[] tf = given[a]; given[a] = given[b]; given[b] = tf; tf = goldCells[a]; goldCells[a] = goldCells[b]; goldCells[b] = tf;
        if (fbRow == a) fbRow = b; else if (fbRow == b) fbRow = a;
    }

    void swapCols(int a, int b) {
        for (int r = 0; r < 9; r++) {
            int t = grid[r][a]; grid[r][a] = grid[r][b]; grid[r][b] = t;
            t = solution[r][a]; solution[r][a] = solution[r][b]; solution[r][b] = t;
            boolean f = given[r][a]; given[r][a] = given[r][b]; given[r][b] = f;
            f = goldCells[r][a]; goldCells[r][a] = goldCells[r][b]; goldCells[r][b] = f;
        }
        if (fbCol == a) fbCol = b; else if (fbCol == b) fbCol = a;
    }

    void addScore(int pts) { score += pts; highScore = Math.max(highScore, score); }

    void loadScores() {
        for (int l = 0; l < 3; l++) for (int i = 0; i < 5; i++) {
            topScores[l][i] = prefs.getInt("score" + l + "_" + i, 0);
            topNames[l][i] = prefs.get("name" + l + "_" + i, "");
        }
    }

    void recordScore() {
        if (recorded || score <= 0) return;
        recorded = true;
        int pos = 5;
        for (int i = 0; i < 5; i++) if (score > topScores[level][i]) { pos = i; break; }
        if (pos == 5) return;
        for (int i = 4; i > pos; i--) { topScores[level][i] = topScores[level][i - 1]; topNames[level][i] = topNames[level][i - 1]; }
        topScores[level][pos] = score; topNames[level][pos] = name;
        for (int i = 0; i < 5; i++) { prefs.putInt("score" + level + "_" + i, topScores[level][i]); prefs.put("name" + level + "_" + i, topNames[level][i]); }
    }

    int[] randomOrder(int n) {
        int[] list = new int[n];
        for (int i = 0; i < n; i++) list[i] = i;
        for (int i = n - 1; i > 0; i--) { int j = rng.nextInt(i + 1), t = list[i]; list[i] = list[j]; list[j] = t; }
        return list;
    }

    int[] shuffledOrder() {
        int[] groups = randomOrder(3), res = new int[9]; int idx = 0;
        for (int g = 0; g < 3; g++) for (int i : randomOrder(3)) res[idx++] = groups[g] * 3 + i;
        return res;
    }

    void makePuzzle(int clues) {
        int[] digits = randomOrder(9), rOrder = shuffledOrder(), cOrder = shuffledOrder();
        for (int r = 0; r < 9; r++) for (int c = 0; c < 9; c++) {
            int rr = rOrder[r], val = digits[(3 * (rr % 3) + rr / 3 + cOrder[c]) % 9] + 1;
            solution[r][c] = grid[r][c] = val;
        }
        int left = 81;
        for (int cell : randomOrder(81)) {
            if (left <= clues) break;
            int r = cell / 9, c = cell % 9, old = grid[r][c]; grid[r][c] = 0;
            if (countSolutions() == 1) left--; else grid[r][c] = old;
        }
        for (int r = 0; r < 9; r++) for (int c = 0; c < 9; c++) given[r][c] = grid[r][c] != 0;
    }

    boolean isSafe(int r, int c, int num) {
        for (int i = 0; i < 9; i++) if (grid[r][i] == num || grid[i][c] == num || grid[r / 3 * 3 + i / 3][c / 3 * 3 + i % 3] == num) return false;
        return true;
    }

    int countSolutions() {
        int br = -1, bc = -1, best = 10;
        for (int r = 0; r < 9; r++) for (int c = 0; c < 9; c++) if (grid[r][c] == 0) {
            int cnt = 0; for (int n = 1; n <= 9; n++) if (isSafe(r, c, n)) cnt++;
            if (cnt < best) { best = cnt; br = r; bc = c; }
        }
        if (br == -1) return 1;
        int total = 0;
        for (int n = 1; n <= 9; n++) if (isSafe(br, bc, n)) { grid[br][bc] = n; if (total < 2) total += countSolutions(); grid[br][bc] = 0; }
        return total;
    }

    void printBoard() {
        System.out.println("---- GRID (0 = walang laman) ----");
        for (int r = 0; r < 9; r++) System.out.println(Arrays.toString(grid[r]));
        System.out.println("---- SOLUTION ----");
        for (int r = 0; r < 9; r++) System.out.println(Arrays.toString(solution[r]));
    }

    void drawText(Graphics2D g, String s, int x, int y, int size) { g.setFont(new Font("Verdana", Font.BOLD, size)); g.drawString(s, x, y); }
    void drawCentered(Graphics2D g, String s, int cx, int cy, int size) {
        g.setFont(new Font("Verdana", Font.BOLD, size));
        g.drawString(s, cx - g.getFontMetrics().stringWidth(s) / 2, cy + size * 2 / 5);
    }

    void drawWrapped(Graphics2D g, String text, int cx, int y, int size, int maxW, int gap) {
        g.setFont(new Font("Verdana", Font.BOLD, size));
        FontMetrics fm = g.getFontMetrics();
        String line = "";
        for (String w : text.split(" ")) {
            String next = line.isEmpty() ? w : line + " " + w;
            if (fm.stringWidth(next) > maxW && !line.isEmpty()) { drawCentered(g, line, cx, y, size); y += size + gap; line = w; }
            else line = next;
        }
        drawCentered(g, line, cx, y, size);
    }

    void drawBox(Graphics2D g, Color fill, int x, int y, int w, int h, int arc, float line) {
        g.setColor(fill); g.fillRoundRect(x, y, w, h, arc, arc);
        g.setColor(INK); g.setStroke(new BasicStroke(line)); g.drawRoundRect(x, y, w, h, arc, arc);
    }

    void drawStar(Graphics2D g, int cx, int cy, int size, Color fill) {
        Polygon star = new Polygon();
        for (int i = 0; i < 10; i++) {
            double rad = (i % 2 == 0) ? size : size * 0.42, ang = -Math.PI / 2 + i * Math.PI / 5;
            star.addPoint((int) (cx + rad * Math.cos(ang)), (int) (cy + rad * Math.sin(ang)));
        }
        g.setColor(fill); g.fillPolygon(star);
        g.setColor(INK); g.setStroke(new BasicStroke(1.6f)); g.drawPolygon(star);
    }

    void drawTitle(Graphics2D g, String word, int y) {
        int x = (427 - word.length() * 25) / 2;
        for (int i = 0; i < word.length(); i++, x += 25) {
            Graphics2D t = (Graphics2D) g.create();
            t.rotate(Math.toRadians(i % 2 == 0 ? -8 : 7), x + 11, y + 11);
            drawBox(t, YELLOW, x, y, 22, 22, 7, 2f);
            drawCentered(t, "" + word.charAt(i), x + 11, y + 11, 15);
            t.dispose();
        }
    }

    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (screen == PLAY && isQuaking()) {
            int sh = (int) Math.ceil(7.0 * (quakeUntil - System.currentTimeMillis()) / QUAKE_MS);
            g.translate(rng.nextInt(2 * sh + 1) - sh, rng.nextInt(2 * sh + 1) - sh);
        }
        if (screen == PLAY) drawGame(g);
        else if (screen == HELP) drawHelp(g);
        else if (screen == SCORES) drawScores(g);
        else if (screen == NAME) drawName(g);
        else {
            drawTitle(g, screen == LEVEL ? "CHOOSE" : "EARTHQUAKE", 26);
            drawTitle(g, screen == LEVEL ? "DIFFICULTY" : "SUDOKU", 64);
            drawGrid(g, GRID_X, 100);
        }
        if (menuOpen) drawBox(g, YELLOW, 90, 170, 247, 215, 24, 4f);
        String[] labels = getItems();
        for (int i = 0; i < labels.length; i++) {
            if (i == hoverItem) { g.setColor(GOLD); g.fillRoundRect(itemX(), itemY(i) - 16, itemWidth(), 32, 14, 14); }
            drawStar(g, itemX() + 24, itemY(i), 11, INK);
            drawText(g, labels[i], itemX() + 45, itemY(i) + 7, 20);
        }
    }

    void drawName(Graphics2D g) {
        drawTitle(g, "WHAT'S YOUR", 26); drawTitle(g, "NAME?", 64);
        drawBox(g, YELLOW, 30, 120, 367, 330, 24, 4f); drawBox(g, CREAM, 60, 160, 307, 46, 14, 3f);
        g.setColor(INK); drawCentered(g, name, 213, 183, 22);
        boolean typing = comment.isEmpty();
        if (typing && cursorOn) g.fillRect(213 + g.getFontMetrics().stringWidth(name) / 2 + 3, 170, 2, 26);
        if (typing) drawCentered(g, nameNote.isEmpty() ? "Type your name, then press Enter" : nameNote, 213, 240, 12);
        else drawWrapped(g, comment, 213, 280, 15, 290, 10);
    }

    void drawHelp(Graphics2D g) {
        drawTitle(g, "HOW TO", 26); drawTitle(g, "PLAY", 64);
        drawBox(g, YELLOW, 30, 100, 367, 395, 24, 4f);
        for (int i = 0; i < HELP_LINES.length; i++) drawText(g, HELP_LINES[i], 50, 130 + i * 24, 14);
    }

    void drawScores(Graphics2D g) {
        drawTitle(g, "HIGH", 26); drawTitle(g, "SCORES", 64);
        drawBox(g, YELLOW, 30, 100, 367, 395, 24, 4f);
        for (int lvl = 0; lvl < 3; lvl++) {
            int y = 128 + lvl * 120;
            drawText(g, LEVEL_NAMES[lvl].toUpperCase(), 50, y, 14);
            for (int i = 0; i < 5; i++) {
                int ly = y + 20 + i * 17;
                drawText(g, (i + 1) + ".", 70, ly, 12);
                drawText(g, topScores[lvl][i] > 0 ? "" + topScores[lvl][i] : "-", 100, ly, 12);
                if (topScores[lvl][i] > 0) drawText(g, topNames[lvl][i], 190, ly, 12);
            }
        }
    }

    void drawGame(Graphics2D g) {
        g.setColor(INK);
        drawCentered(g, "DIFFICULTY: " + LEVEL_NAMES[level].toUpperCase(), 213, 20, 16);
        for (int i = 0; i < 3; i++) drawStar(g, 84 + i * 38, 58, 17, i < lives ? GOLD : CREAM);
        for (int i = 0; i < 3; i++) g.fillRoundRect(343, 52 + i * 10, 26, 5, 4, 4);
        drawText(g, "High score: " + highScore, 74, 112, 16); drawText(g, "Score: " + score, 74, 140, 16);
        g.setFont(new Font("Verdana", Font.BOLD, 12));
        g.drawString(msg1, 368 - g.getFontMetrics().stringWidth(msg1), 92);
        drawCentered(g, msg2, 213, 552, 12);
        drawGrid(g, GRID_X, PLAY_GRID_Y);
        for (int n = 1; n <= 9; n++) {
            int cnt = 0;
            for (int[] row : grid) for (int v : row) if (v == n) cnt++;
            Color c = (cnt == 9) ? KHAKI : (pickedNumber() == n ? SAME_BLUE : YELLOW);
            drawBox(g, c, 16 + n * 36, 492, 30, 34, 0, 2f);
            drawCentered(g, "" + n, 31 + n * 36, 509, 22);
        }
        if (state != 0) {
            drawBox(g, state == 1 ? YELLOW : ROSE, 75, 230, 276, 160, 24, 4f);
            drawCentered(g, state == 1 ? "YOU SOLVED IT!" : "GAME OVER", 213, 260, 24);
            drawCentered(g, "Final score: " + score, 213, 292, 16);
            drawWrapped(g, endComment, 213, 320, 12, 250, 6);
            drawCentered(g, "Click to continue", 213, 372, 12);
        }
    }

    Color cellColor(int r, int c) {
        if (winRow > 0 && r < winRow) return BRIGHT_GOLD;
        if (fbType == 2 && flashOn && related(r, c, fbRow, fbCol)) return FLASH_RED;
        if (goldCells[r][c]) return BRIGHT_GOLD;
        if (r == selRow && c == selCol) return SKY;
        if (pickedNumber() != 0 && grid[r][c] == pickedNumber()) return SAME_BLUE;
        if (selRow >= 0 && related(r, c, selRow, selCol)) return LIGHT_BLUE;
        return given[r][c] ? GOLD : YELLOW;
    }

    void drawGrid(Graphics2D g, int gx, int gy) {
        boolean playing = screen == PLAY, wiggle = playing && isQuaking();
        double str = wiggle ? (quakeUntil - System.currentTimeMillis()) / (double) QUAKE_MS : 0;
        for (int r = 0; r < 9; r++) for (int c = 0; c < 9; c++) {
            int x = gx + c * CELL, y = gy + r * CELL;
            g.setColor(playing ? cellColor(r, c) : YELLOW); g.fillRect(x, y, CELL, CELL);
            int num = playing ? grid[r][c] : (r == 0 ? c + 1 : 0);
            Color tc = INK;
            if (playing && fbType != 0 && r == fbRow && c == fbCol) { num = fbNum; tc = fbType == 1 ? GREEN : WRONG_RED; }
            if (num != 0) {
                Graphics2D t = (Graphics2D) g.create(); t.setColor(tc);
                if (wiggle) {
                    t.translate((rng.nextDouble() - 0.5) * 6 * str, (rng.nextDouble() - 0.5) * 6 * str);
                    t.rotate((rng.nextDouble() - 0.5) * 0.9 * str, x + 17, y + 17);
                }
                drawCentered(t, "" + num, x + 17, y + 17, 24); t.dispose();
            }
        }
        g.setColor(INK);
        for (int i = 0; i <= 9; i++) {
            int th = (i % 9 == 0) ? 7 : (i % 3 == 0 ? 4 : 1);
            g.fillRect(gx + i * CELL - th / 2, gy - 3, th, 9 * CELL + 7);
            g.fillRect(gx - 3, gy + i * CELL - th / 2, 9 * CELL + 7, th);
        }
    }

    public static void main(String[] args) {
        JFrame frame = new JFrame("Earthquake Sudoku");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        EarthquakeSudoku game = new EarthquakeSudoku();
        frame.add(game); frame.pack(); frame.setResizable(false); frame.setLocationRelativeTo(null);
        frame.setVisible(true); game.requestFocusInWindow();
    }
}
