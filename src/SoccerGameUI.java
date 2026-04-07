import javax.swing.*;
import java.awt.*;

public class SoccerGameUI extends JFrame {
    private final JPanel fieldPanel;
    private final JButton startButton, stopButton;
    private final JLabel scoreLabel;
    private final JComboBox<String> agentASelector;
    private javax.swing.Timer timer;
    private SoccerGameLogic.Agent agentA, agentB;
    private SoccerGameLogic.GameState currentState;
    private int scoreA, scoreB;
    private boolean running = false;
    private static final int CELL_SIZE = 70, ROWS = 4, COLS = 5, GOAL_WIDTH = CELL_SIZE;

    public SoccerGameUI(SoccerGameLogic.Agent qrPolicy, SoccerGameLogic.Agent mrPolicy) {
        setTitle("Футбол - Демонстрация стратегий");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        currentState = SoccerGameLogic.GameState.getInitialState();
        scoreA = scoreB = 0;

        fieldPanel = new JPanel() {
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (currentState != null) drawField(g);
            }
        };
        fieldPanel.setPreferredSize(new Dimension(GOAL_WIDTH + COLS * CELL_SIZE + GOAL_WIDTH, ROWS * CELL_SIZE));
        add(fieldPanel, BorderLayout.CENTER);

        JPanel controlPanel = new JPanel();
        startButton = new JButton("Старт");
        stopButton = new JButton("Стоп");
        stopButton.setEnabled(false);
        agentASelector = new JComboBox<>(new String[]{"QR (Q-learning)", "MR (Minimax-Q)", "Random"});
        scoreLabel = new JLabel("Счёт: A 0 : 0 B");
        controlPanel.add(new JLabel("Игрок A:"));
        controlPanel.add(agentASelector);
        controlPanel.add(new JLabel("Игрок B: Random"));
        controlPanel.add(startButton);
        controlPanel.add(stopButton);
        controlPanel.add(scoreLabel);
        add(controlPanel, BorderLayout.SOUTH);

        startButton.addActionListener(e -> {
            if (running) return;
            running = true;
            startButton.setEnabled(false);
            stopButton.setEnabled(true);
            agentA = getAgentFromSelection(agentASelector, qrPolicy, mrPolicy);
            agentB = new SoccerGameLogic.RandomAgent(); // Игрок B всегда Random
            currentState = SoccerGameLogic.GameState.getInitialState();
            scoreA = scoreB = 0;
            updateScoreLabel();
            fieldPanel.repaint();
            timer = new javax.swing.Timer(400, evt -> step());
            timer.start();
        });

        stopButton.addActionListener(e -> {
            running = false;
            if (timer != null) timer.stop();
            startButton.setEnabled(true);
            stopButton.setEnabled(false);
        });

        pack();
        setLocationRelativeTo(null);
    }

    private SoccerGameLogic.Agent getAgentFromSelection(JComboBox<String> sel,
                                                        SoccerGameLogic.Agent qr,
                                                        SoccerGameLogic.Agent mr) {
        String s = (String) sel.getSelectedItem();
        if (s.startsWith("QR")) return qr;
        else if (s.startsWith("MR")) return mr;
        else return new SoccerGameLogic.RandomAgent();
    }

    private void step() {
        if (agentA == null || agentB == null || currentState == null) return;
        SoccerGameLogic.Action actionA = agentA.getAction(currentState);
        SoccerGameLogic.Action actionB = agentB.getAction(currentState);
        Object[] res = SoccerGameLogic.GameEngine.step(currentState, actionA, actionB);
        SoccerGameLogic.GameState ns = (SoccerGameLogic.GameState) res[0];
        double reward = (Double) res[1];
        boolean goal = (Boolean) res[2];
        if (goal) {
            if (reward > 0) scoreA++;
            else if (reward < 0) scoreB++;
            updateScoreLabel();
        }
        currentState = ns;
        fieldPanel.repaint();
    }

    private void updateScoreLabel() {
        scoreLabel.setText("Счёт: A " + scoreA + " : " + scoreB + " B");
    }

    private void drawField(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        g2.setColor(Color.WHITE);
        g2.fillRect(0, 0, fieldPanel.getWidth(), fieldPanel.getHeight());
        int goalTopY = CELL_SIZE, goalHeight = 2 * CELL_SIZE;

        // левые ворота (A)
        g2.setColor(new Color(255, 255, 200));
        g2.fillRect(0, goalTopY, GOAL_WIDTH, goalHeight);
        g2.setColor(Color.BLACK);
        g2.drawRect(0, goalTopY, GOAL_WIDTH, goalHeight);
        g2.drawString("A", GOAL_WIDTH/3, goalTopY + CELL_SIZE);

        // поле
        int fieldX = GOAL_WIDTH;
        g2.setColor(new Color(34,139,34));
        g2.fillRect(fieldX, 0, COLS*CELL_SIZE, ROWS*CELL_SIZE);
        g2.setColor(Color.WHITE);
        for (int i=0; i<=ROWS; i++) g2.drawLine(fieldX, i*CELL_SIZE, fieldX+COLS*CELL_SIZE, i*CELL_SIZE);
        for (int i=0; i<=COLS; i++) g2.drawLine(fieldX+i*CELL_SIZE, 0, fieldX+i*CELL_SIZE, ROWS*CELL_SIZE);

        // правые ворота (B)
        int rightX = fieldX + COLS*CELL_SIZE;
        g2.setColor(new Color(255,255,200));
        g2.fillRect(rightX, goalTopY, GOAL_WIDTH, goalHeight);
        g2.setColor(Color.BLACK);
        g2.drawRect(rightX, goalTopY, GOAL_WIDTH, goalHeight);
        g2.drawString("B", rightX + GOAL_WIDTH/3, goalTopY + CELL_SIZE);

        // игроки
        int aX = fieldX + currentState.posA.col*CELL_SIZE + CELL_SIZE/4;
        int aY = currentState.posA.row*CELL_SIZE + CELL_SIZE/4;
        int bX = fieldX + currentState.posB.col*CELL_SIZE + CELL_SIZE/4;
        int bY = currentState.posB.row*CELL_SIZE + CELL_SIZE/4;

        g2.setColor(Color.BLUE);
        g2.fillOval(aX, aY, CELL_SIZE/2, CELL_SIZE/2);
        g2.setColor(Color.RED);
        g2.fillOval(bX, bY, CELL_SIZE/2, CELL_SIZE/2);
        g2.setColor(Color.WHITE);
        g2.drawString("A", aX+CELL_SIZE/6, aY+CELL_SIZE/3);
        g2.drawString("B", bX+CELL_SIZE/6, bY+CELL_SIZE/3);

        // мяч
        g2.setColor(Color.ORANGE);
        if (currentState.aHasBall) g2.fillOval(aX+CELL_SIZE/4, aY+CELL_SIZE/4, CELL_SIZE/4, CELL_SIZE/4);
        else g2.fillOval(bX+CELL_SIZE/4, bY+CELL_SIZE/4, CELL_SIZE/4, CELL_SIZE/4);
    }

    public static void main(String[] args) {
        System.out.println("Начало обучения...");

        // Обучаем Q-learning агента
        SoccerGameLogic.QLearningAgent qlAgent = SoccerGameLogic.Trainer.trainQLearning();
        SoccerGameLogic.Agent qrPolicy = qlAgent.getGreedyPolicy();

        // Обучаем Minimax-Q агента
        SoccerGameLogic.MinimaxQLearningAgent minimaxAgent = SoccerGameLogic.Trainer.trainMinimaxQ();
        SoccerGameLogic.Agent mrPolicy = minimaxAgent.getGreedyPolicy();

        System.out.println("Обучение завершено. Оценка...");

        // Оценка агентов
        SoccerGameLogic.Evaluator.EvaluationResult qrRes = SoccerGameLogic.Evaluator.evaluate(qrPolicy, 100_000, 0.1);
        SoccerGameLogic.Evaluator.EvaluationResult mrRes = SoccerGameLogic.Evaluator.evaluate(mrPolicy, 100_000, 0.1);

        System.out.printf("\nQR против Random: игры = %d, %% побед = %.2f%%\n", qrRes.games, qrRes.winPercent);
        System.out.printf("MR против Random: игры = %d, %% побед = %.2f%%\n", mrRes.games, mrRes.winPercent);

        SwingUtilities.invokeLater(() -> new SoccerGameUI(qrPolicy, mrPolicy).setVisible(true));
    }
}