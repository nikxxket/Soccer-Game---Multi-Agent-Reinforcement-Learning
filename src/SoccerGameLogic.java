import java.util.*;

public class SoccerGameLogic {
    public enum Action {
        NORTH(-1, 0), SOUTH(1, 0), EAST(0, 1), WEST(0, -1), STAND(0, 0);

        final int dr, dc;

        Action(int dr, int dc) {
            this.dr = dr;
            this.dc = dc;
        }

        public Action mirror() {
            switch (this) {
                case EAST: return WEST;
                case WEST: return EAST;
                default: return this;
            }
        }
    }

    public static class Position {
        int row, col;
        public Position(int row, int col) { this.row = row; this.col = col; }
        @Override public boolean equals(Object o) {
            if (!(o instanceof Position)) return false;
            Position p = (Position) o;
            return row == p.row && col == p.col;
        }
        @Override public int hashCode() { return 31 * row + col; }
        @Override public String toString() { return "(" + row + "," + col + ")"; }
    }

    public static class GameState {
        Position posA, posB;
        boolean aHasBall;
        public GameState(Position posA, Position posB, boolean aHasBall) {
            this.posA = posA; this.posB = posB; this.aHasBall = aHasBall;
        }
        public static GameState getInitialState() {
            return new GameState(new Position(1, 0), new Position(1, 4), false);
        }
        public int encode() {
            int aIdx = posA.row * 5 + posA.col;
            int bIdx = posB.row * 5 + posB.col;
            int ballBit = aHasBall ? 1 : 0;
            return (aIdx * 20 + bIdx) * 2 + ballBit;
        }
        @Override public boolean equals(Object o) {
            if (!(o instanceof GameState)) return false;
            GameState s = (GameState) o;
            return aHasBall == s.aHasBall && posA.equals(s.posA) && posB.equals(s.posB);
        }
        @Override public int hashCode() { return Objects.hash(posA, posB, aHasBall); }
    }

    public static class GameEngine {
        private static final Random random = new Random();
        private static final int ROWS = 4, COLS = 5;

        private static class TurnResult {
            Position newPosA, newPosB;
            boolean newAHasBall, goalScored;
            double reward;
        }

        private static boolean isGoal(boolean isA, Action act, Position posA, Position posB, boolean aHasBall) {
            if (isA) {
                return act == Action.EAST && posA.col == COLS - 1 && (posA.row == 1 || posA.row == 2) && aHasBall;
            } else {
                return act == Action.WEST && posB.col == 0 && (posB.row == 1 || posB.row == 2) && !aHasBall;
            }
        }

        private static TurnResult processTurn(boolean isA, Action act, TurnResult current,
                                              Position initialPosA, Position initialPosB, boolean initialAHasBall) {
            TurnResult res = new TurnResult();
            res.newPosA = current.newPosA == null ? new Position(initialPosA.row, initialPosA.col) : new Position(current.newPosA.row, current.newPosA.col);
            res.newPosB = current.newPosB == null ? new Position(initialPosB.row, initialPosB.col) : new Position(current.newPosB.row, current.newPosB.col);
            res.newAHasBall = current.newAHasBall;
            res.goalScored = false;
            res.reward = 0;

            if (isGoal(isA, act, res.newPosA, res.newPosB, res.newAHasBall)) {
                res.goalScored = true;
                res.reward = isA ? 1.0 : -1.0;
                res.newPosA = new Position(1, 0);
                res.newPosB = new Position(1, 4);
                res.newAHasBall = random.nextBoolean();
                return res;
            }

            Position moverPos = isA ? res.newPosA : res.newPosB;
            Position otherPos = isA ? res.newPosB : res.newPosA;
            int newRow = moverPos.row + act.dr;
            int newCol = moverPos.col + act.dc;
            if (newRow < 0 || newRow >= ROWS || newCol < 0 || newCol >= COLS) {
                newRow = moverPos.row; newCol = moverPos.col;
            }
            Position newPos = new Position(newRow, newCol);

            if (newPos.equals(otherPos)) {
                if (isA) res.newAHasBall = false;
                else res.newAHasBall = true;
            } else {
                if (isA) res.newPosA = newPos;
                else res.newPosB = newPos;
            }
            return res;
        }

        public static Object[] step(GameState state, Action actionA, Action actionB) {
            Position posA = new Position(state.posA.row, state.posA.col);
            Position posB = new Position(state.posB.row, state.posB.col);
            boolean aHasBall = state.aHasBall;
            boolean aFirst = random.nextBoolean();
            TurnResult result = new TurnResult();
            result.newPosA = null; result.newPosB = null;
            result.newAHasBall = aHasBall;
            result.goalScored = false; result.reward = 0;

            if (aFirst) {
                TurnResult afterA = processTurn(true, actionA, result, posA, posB, aHasBall);
                if (afterA.goalScored) return new Object[]{new GameState(afterA.newPosA, afterA.newPosB, afterA.newAHasBall), afterA.reward, true};
                TurnResult afterB = processTurn(false, actionB, afterA, posA, posB, aHasBall);
                return new Object[]{new GameState(afterB.newPosA, afterB.newPosB, afterB.newAHasBall), afterB.reward, afterB.goalScored};
            } else {
                TurnResult afterB = processTurn(false, actionB, result, posA, posB, aHasBall);
                if (afterB.goalScored) return new Object[]{new GameState(afterB.newPosA, afterB.newPosB, afterB.newAHasBall), afterB.reward, true};
                TurnResult afterA = processTurn(true, actionA, afterB, posA, posB, aHasBall);
                return new Object[]{new GameState(afterA.newPosA, afterA.newPosB, afterA.newAHasBall), afterA.reward, afterA.goalScored};
            }
        }
    }

    public interface Agent {
        Action getAction(GameState state);
    }

    public static class RandomAgent implements Agent {
        private static final Random random = new Random();
        private final Action[] actions = Action.values();
        public Action getAction(GameState state) { return actions[random.nextInt(actions.length)]; }
    }

    public static class QLearningAgent implements Agent {
        private final double[][] Q;
        private final double alpha, gamma, epsilon;
        private final Random random = new Random();
        public QLearningAgent(double alpha, double gamma, double epsilon) {
            this.alpha = alpha; this.gamma = gamma; this.epsilon = epsilon;
            this.Q = new double[800][5];
            for (int i = 0; i < 800; i++) for (int j = 0; j < 5; j++) Q[i][j] = random.nextDouble() * 0.01;
        }
        public Action getAction(GameState state) {
            int s = state.encode();
            if (random.nextDouble() < epsilon) return Action.values()[random.nextInt(5)];
            return greedyAction(s);
        }
        public Action greedyAction(int s) {
            double max = Double.NEGATIVE_INFINITY;
            int best = 0;
            for (int a = 0; a < 5; a++) if (Q[s][a] > max) { max = Q[s][a]; best = a; }
            return Action.values()[best];
        }
        public void update(GameState state, Action actionA, Action actionB, double reward, GameState nextState) {
            int s = state.encode(), a = actionA.ordinal(), ns = nextState.encode();
            double maxNext = Double.NEGATIVE_INFINITY;
            for (int na = 0; na < 5; na++) maxNext = Math.max(maxNext, Q[ns][na]);
            double td = reward + gamma * maxNext - Q[s][a];
            Q[s][a] += alpha * td;
        }
        public Agent getGreedyPolicy() { return state -> greedyAction(state.encode()); }
    }

    public static class MinimaxQLearningAgent {
        private final double[][][] Q;
        private final double alpha, gamma, epsilon;
        private final Random random = new Random();
        public MinimaxQLearningAgent(double alpha, double gamma, double epsilon) {
            this.alpha = alpha; this.gamma = gamma; this.epsilon = epsilon;
            this.Q = new double[800][5][5];
            for (int i = 0; i < 800; i++) for (int j = 0; j < 5; j++) for (int k = 0; k < 5; k++) Q[i][j][k] = random.nextDouble() * 0.01;
        }
        private double value(int s) {
            double best = Double.NEGATIVE_INFINITY;
            for (int a = 0; a < 5; a++) {
                double worst = Double.POSITIVE_INFINITY;
                for (int b = 0; b < 5; b++) worst = Math.min(worst, Q[s][a][b]);
                best = Math.max(best, worst);
            }
            return best;
        }
        public Action getAction(GameState state, boolean greedy) {
            int s = state.encode();
            if (!greedy && random.nextDouble() < epsilon) return Action.values()[random.nextInt(5)];
            double bestVal = Double.NEGATIVE_INFINITY;
            int bestAction = 0;
            for (int a = 0; a < 5; a++) {
                double worst = Double.POSITIVE_INFINITY;
                for (int b = 0; b < 5; b++) worst = Math.min(worst, Q[s][a][b]);
                if (worst > bestVal) { bestVal = worst; bestAction = a; }
            }
            return Action.values()[bestAction];
        }
        public void update(GameState state, Action actionA, Action actionB, double reward, GameState nextState) {
            int s = state.encode(), a = actionA.ordinal(), b = actionB.ordinal(), ns = nextState.encode();
            double td = reward + gamma * value(ns) - Q[s][a][b];
            Q[s][a][b] += alpha * td;
        }
        public Agent getGreedyPolicy() { return state -> getAction(state, true); }
    }

    public static class Trainer {
        private static final int TOTAL_STEPS = 500_000;

        public static QLearningAgent trainQLearning() {
            QLearningAgent agent = new QLearningAgent(0.2, 0.95, 0.2);
            RandomAgent opp = new RandomAgent();
            GameState state = GameState.getInitialState();
            for (int step = 0; step < TOTAL_STEPS; step++) {
                Action a = agent.getAction(state);
                Action b = opp.getAction(state);
                Object[] res = GameEngine.step(state, a, b);
                GameState ns = (GameState) res[0];
                double r = (Double) res[1];
                agent.update(state, a, b, r, ns);
                state = ns;
                if (step % 100_000 == 0 && step > 0) System.out.println("Q-learning: " + step + " steps");
            }
            return agent;
        }

        public static MinimaxQLearningAgent trainMinimaxQ() {
            MinimaxQLearningAgent agent = new MinimaxQLearningAgent(0.2, 0.95, 0.2);
            RandomAgent opp = new RandomAgent();
            GameState state = GameState.getInitialState();
            for (int step = 0; step < TOTAL_STEPS; step++) {
                Action a = agent.getAction(state, false);
                Action b = opp.getAction(state);
                Object[] res = GameEngine.step(state, a, b);
                GameState ns = (GameState) res[0];
                double r = (Double) res[1];
                agent.update(state, a, b, r, ns);
                state = ns;
                if (step % 100_000 == 0 && step > 0) System.out.println("Minimax-Q: " + step + " steps");
            }
            return agent;
        }
    }

    public static class Evaluator {
        public static EvaluationResult evaluate(Agent agent, int maxSteps, double drawProb) {
            RandomAgent opp = new RandomAgent();
            Random rand = new Random();
            int games = 0, wins = 0, steps = 0, scoreA = 0, scoreB = 0;
            GameState state = GameState.getInitialState();
            while (steps < maxSteps) {
                Action a = agent.getAction(state);
                Action b = opp.getAction(state);
                Object[] res = GameEngine.step(state, a, b);
                GameState ns = (GameState) res[0];
                double r = (Double) res[1];
                boolean goal = (Boolean) res[2];
                if (goal) { if (r > 0) scoreA++; else scoreB++; }
                state = ns;
                steps++;
                if (rand.nextDouble() < drawProb) {
                    games++;
                    if (scoreA > scoreB) wins++;
                    scoreA = scoreB = 0;
                    state = GameState.getInitialState();
                }
            }
            double winRate = games == 0 ? 0 : 100.0 * wins / games;
            return new EvaluationResult(games, winRate);
        }

        public static class EvaluationResult {
            public final int games;
            public final double winPercent;
            public EvaluationResult(int g, double wp) {
                games = g;
                winPercent = wp;
            }
        }
    }
}