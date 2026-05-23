import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public class App {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("AquaSphere XR");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setMinimumSize(new Dimension(980, 680));
            frame.setContentPane(new AquariumPanel());
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}

class AquariumPanel extends JPanel {
    private final Random random = new Random(7);
    private final List<Bubble> bubbles = new ArrayList<>();
    private final List<Fish> fish = new ArrayList<>();
    private final List<Food> foodDrops = new ArrayList<>();
    private final List<FishSnapshot> fishSnapshots = new ArrayList<>();
    private final List<EatBurst> eatBursts = new ArrayList<>();
    private double aquariumZoom = 1.0;
    private double environmentPan = 0.0;
    private int speciesMode = 0;
    private int evolutionGeneration = 0;
    private int fishEvolutionStage = 0;
    private int bitesUntilEvolution = 3;
    private double evolutionEnergy = 45.0;
    private int pressX = 0;
    private int pressY = 0;
    private String activeGesture = "Thumb tap ready";
    private long startedAt = System.nanoTime();

    AquariumPanel() {
        setPreferredSize(new Dimension(1180, 760));
        setBackground(Color.BLACK);
        setFocusable(true);
        seedScene();

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                seedScene();
            }
        });

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                requestFocusInWindow();
                pressX = event.getX();
                pressY = event.getY();
            }

            @Override
            public void mouseClicked(MouseEvent event) {
                int action = controlActionAt(event.getX(), event.getY());
                if (event.getClickCount() >= 2) {
                    triggerNeuralBandGesture("thumb_double_tap");
                } else if (action == 0) {
                    triggerNeuralBandGesture("thumb_tap");
                } else if (action == 1) {
                    triggerNeuralBandGesture("thumb_swipe_right");
                } else if (action == 2) {
                    triggerNeuralBandGesture("pinch_roll_right");
                } else if (action == 3) {
                    triggerNeuralBandGesture("thumb_double_tap");
                }
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent event) {
                if (pressY < getHeight() - 280) {
                    return;
                }

                int deltaX = event.getX() - pressX;
                if (Math.abs(deltaX) > 42) {
                    triggerNeuralBandGesture(deltaX > 0 ? "thumb_swipe_right" : "thumb_swipe_left");
                    pressX = event.getX();
                }
            }
        });

        addMouseWheelListener((MouseWheelEvent event) -> {
            if (event.getWheelRotation() < 0) {
                triggerNeuralBandGesture("pinch_roll_right");
            } else {
                triggerNeuralBandGesture("pinch_roll_left");
            }
        });

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent event) {
                if (event.getKeyCode() == KeyEvent.VK_SPACE || event.getKeyCode() == KeyEvent.VK_ENTER) {
                    triggerNeuralBandGesture("thumb_tap");
                } else if (event.getKeyCode() == KeyEvent.VK_LEFT) {
                    triggerNeuralBandGesture("thumb_swipe_left");
                } else if (event.getKeyCode() == KeyEvent.VK_RIGHT) {
                    triggerNeuralBandGesture("thumb_swipe_right");
                } else if (event.getKeyCode() == KeyEvent.VK_EQUALS || event.getKeyCode() == KeyEvent.VK_PLUS) {
                    triggerNeuralBandGesture("pinch_roll_right");
                } else if (event.getKeyCode() == KeyEvent.VK_MINUS) {
                    triggerNeuralBandGesture("pinch_roll_left");
                } else if (event.getKeyCode() == KeyEvent.VK_D) {
                    triggerNeuralBandGesture("thumb_double_tap");
                }
            }
        });

        new Timer(16, event -> repaint()).start();
    }

    private void triggerNeuralBandGesture(String gesture) {
        if ("thumb_tap".equals(gesture)) {
            feedFish();
            activeGesture = "Thumb tap: feed selected";
        } else if ("thumb_swipe_left".equals(gesture)) {
            panEnvironment(-44);
            addEvolutionEnergy(5.0);
            activeGesture = "Thumb swipe left: reef panned";
        } else if ("thumb_swipe_right".equals(gesture)) {
            panEnvironment(44);
            addEvolutionEnergy(5.0);
            activeGesture = "Thumb swipe right: reef panned";
        } else if ("pinch_roll_left".equals(gesture)) {
            zoomAquarium(-0.08);
            addEvolutionEnergy(4.0);
            activeGesture = "Pinch + wrist roll left: zoom out";
        } else if ("pinch_roll_right".equals(gesture)) {
            zoomAquarium(0.08);
            addEvolutionEnergy(4.0);
            activeGesture = "Pinch + wrist roll right: zoom in";
        } else if ("thumb_double_tap".equals(gesture)) {
            evolveEcosystem();
        }
    }

    private void feedFish() {
        double xRatio = 0.40 + random.nextDouble() * 0.20;
        foodDrops.add(new Food(xRatio, System.nanoTime(), 10 + random.nextInt(7)));
        addEvolutionEnergy(18.0);
    }

    private void addEvolutionEnergy(double amount) {
        evolutionEnergy = Math.min(100.0, evolutionEnergy + amount);
    }

    private void panEnvironment(double delta) {
        environmentPan += delta;
        if (Math.abs(environmentPan) > getWidth()) {
            environmentPan = 0.0;
        }
    }

    private void zoomAquarium(double delta) {
        aquariumZoom = Math.max(0.82, Math.min(1.28, aquariumZoom + delta));
    }

    private void cycleSpecies() {
        speciesMode = (speciesMode + 1) % 3;
        seedFish();
    }

    private void evolveEcosystem() {
        if (evolutionEnergy < 100.0) {
            activeGesture = "Double tap: evolution charge " + Math.round(evolutionEnergy) + "%";
            return;
        }

        evolutionGeneration++;
        evolutionEnergy = 0.0;
        cycleSpecies();
        aquariumZoom = Math.min(1.28, aquariumZoom + 0.04);
        activeGesture = "Evolution complete: generation " + evolutionGeneration;
    }

    private void seedScene() {
        int width = Math.max(getWidth(), 1180);
        int height = Math.max(getHeight(), 760);

        bubbles.clear();
        for (int i = 0; i < 42; i++) {
            bubbles.add(new Bubble(
                random.nextDouble(),
                6 + random.nextInt(18),
                28 + random.nextInt(54),
                random.nextDouble() * 6.0
            ));
        }

        seedFish();

        foodDrops.clear();
        eatBursts.clear();
        startedAt = System.nanoTime();
    }

    private void seedFish() {
        fish.clear();
        if (speciesMode == 0) {
            fish.add(new Fish(FishKind.ANGEL, 0.18, 21.0, 0.12, true, 1.0));
            fish.add(new Fish(FishKind.TETRA, 0.40, 12.0, 0.58, false, 0.86));
            fish.add(new Fish(FishKind.CLOWN, 0.62, 15.0, 0.30, true, 0.94));
            fish.add(new Fish(FishKind.SHARK, 0.75, 28.0, 0.70, false, 1.18));
            fish.add(new Fish(FishKind.TETRA, 0.51, 16.0, 0.02, true, 0.72));
            fish.add(new Fish(FishKind.ANGEL, 0.30, 24.0, 0.74, false, 0.78));
        } else if (speciesMode == 1) {
            fish.add(new Fish(FishKind.TETRA, 0.20, 11.0, 0.06, true, 0.78));
            fish.add(new Fish(FishKind.TETRA, 0.34, 10.0, 0.42, false, 0.70));
            fish.add(new Fish(FishKind.TETRA, 0.48, 13.0, 0.70, true, 0.84));
            fish.add(new Fish(FishKind.TETRA, 0.60, 12.0, 0.18, false, 0.76));
            fish.add(new Fish(FishKind.CLOWN, 0.72, 18.0, 0.54, true, 0.90));
        } else {
            fish.add(new Fish(FishKind.SHARK, 0.24, 30.0, 0.16, true, 1.08));
            fish.add(new Fish(FishKind.ANGEL, 0.44, 20.0, 0.45, false, 1.04));
            fish.add(new Fish(FishKind.CLOWN, 0.62, 17.0, 0.74, true, 0.88));
            fish.add(new Fish(FishKind.SHARK, 0.78, 34.0, 0.86, false, 1.22));
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        double seconds = (System.nanoTime() - startedAt) / 1_000_000_000.0;
        paintOcean(g, seconds);

        Graphics2D scene = (Graphics2D) g.create();
        scene.translate(getWidth() / 2.0, getHeight() / 2.0);
        scene.scale(aquariumZoom, aquariumZoom);
        scene.translate(-getWidth() / 2.0 + environmentPan, -getHeight() / 2.0);
        paintBubbles(scene, seconds);
        paintFish(scene, seconds);
        paintJellyfish(scene, seconds);
        paintFood(scene);
        paintCoral(scene, seconds);
        scene.dispose();

        paintHud(g);
        paintControls(g);

        g.dispose();
    }

    private void paintOcean(Graphics2D g, double seconds) {
        int width = getWidth();
        int height = getHeight();
        g.setPaint(new GradientPaint(0, 0, new Color(0, 78, 96), 0, height, new Color(0, 3, 12)));
        g.fillRect(0, 0, width, height);

        paintGlow(g, width * 0.25, height * 0.10, 380, new Color(57, 213, 229, 34));
        paintGlow(g, width * 0.78, height * 0.82, 520, new Color(45, 116, 255, 28));
        paintGlow(g, width * 0.52, height * 0.46, 300, new Color(217, 70, 239, 15));

        g.setStroke(new BasicStroke(2f));
        for (int i = 0; i < 9; i++) {
            float alpha = 0.045f;
            g.setColor(new Color(180, 245, 255, Math.round(alpha * 255)));
            int x = (int) ((i * 170 + seconds * 16) % (width + 260)) - 130;
            Path2D ray = new Path2D.Double();
            ray.moveTo(x, 0);
            ray.lineTo(x + 70, height);
            ray.lineTo(x + 130, height);
            ray.lineTo(x + 38, 0);
            ray.closePath();
            g.fill(ray);
        }
    }

    private void paintGlow(Graphics2D g, double centerX, double centerY, int size, Color color) {
        for (int radius = size; radius > 0; radius -= 18) {
            int alpha = Math.max(0, color.getAlpha() * radius / size / 2);
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha));
            g.fill(new Ellipse2D.Double(centerX - radius / 2.0, centerY - radius / 2.0, radius, radius));
        }
    }

    private void paintBubbles(Graphics2D g, double seconds) {
        int width = getWidth();
        int height = getHeight();
        for (Bubble bubble : bubbles) {
            double loop = (seconds * bubble.speed + bubble.phase * height) % (height + 150);
            double x = bubble.xRatio * width + Math.sin(seconds * 1.4 + bubble.phase * 8) * 18;
            double y = height + 40 - loop;
            int alpha = (int) Math.max(0, Math.min(140, 140 * Math.sin(Math.min(1.0, loop / (height + 150)) * Math.PI)));
            g.setColor(new Color(255, 255, 255, alpha));
            g.fill(new Ellipse2D.Double(x, y, bubble.size, bubble.size));
            g.setColor(new Color(210, 250, 255, Math.min(170, alpha + 35)));
            g.draw(new Ellipse2D.Double(x + 1, y + 1, bubble.size - 2, bubble.size - 2));
        }
    }

    private void paintFish(Graphics2D g, double seconds) {
        int width = getWidth();
        int height = getHeight();
        int mutationStage = Math.max(evolutionGeneration, fishEvolutionStage);
        long now = System.nanoTime();
        fishSnapshots.clear();
        for (Fish swimmer : fish) {
            double span = width + 260;
            double evolvedSpeed = 1.0 + mutationStage * 0.08;
            double progress = (seconds * evolvedSpeed / swimmer.duration + swimmer.offset) % 1.0;
            double x = swimmer.leftward ? width + 120 - progress * span : -140 + progress * span;
            double y = height * swimmer.yRatio + Math.sin(seconds * 1.5 + swimmer.offset * 10) * (18 + mutationStage * 2);
            boolean eating = isFishEating(x, y, now);

            fishSnapshots.add(new FishSnapshot(x, y, swimmer.leftward, swimmer.kind));

            Graphics2D copy = (Graphics2D) g.create();
            copy.translate(x, y);
            copy.scale(swimmer.leftward ? -1.0 : 1.0, 1.0);
            double chompScale = eating ? 1.08 + Math.sin(seconds * 28.0) * 0.04 : 1.0;
            copy.scale((swimmer.scale + mutationStage * 0.025) * chompScale, swimmer.scale + mutationStage * 0.025);
            paintFishKind(copy, swimmer.kind);
            paintEvolutionTraits(copy, swimmer.kind, seconds + swimmer.offset * 10);
            paintEatingMouth(copy, swimmer.kind, eating);
            copy.dispose();
        }
    }

    private void paintEvolutionTraits(Graphics2D g, FishKind kind, double seconds) {
        int mutationStage = Math.max(evolutionGeneration, fishEvolutionStage);
        if (mutationStage == 0) {
            return;
        }

        int pulse = 90 + (int) (70 * (Math.sin(seconds * 3.0) + 1) / 2);
        Color glow = new Color(125, 255, 214, Math.min(220, pulse + mutationStage * 18));
        g.setColor(glow);
        g.setStroke(new BasicStroke(2f + mutationStage * 0.45f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        if (kind == FishKind.SHARK) {
            g.drawLine(-58, -8, 38, -14);
            g.drawLine(-48, 12, 26, 16);
            fillTriangle(g, 8, -28, 30, -54 - mutationStage * 4, 42, -24);
        } else {
            g.drawArc(-34, -18, 52, 36, 210, 115);
            g.drawArc(-16, -14, 48, 28, 200, 120);
            fillTriangle(g, 0, -18, 18, -42 - mutationStage * 3, 30, -14);
        }

        if (mutationStage >= 2) {
            g.setColor(new Color(255, 255, 255, 75));
            g.fillOval(-18, -7, 8, 8);
            g.fillOval(6, 8, 7, 7);
        }
    }

    private boolean isFishEating(double x, double y, long now) {
        Iterator<EatBurst> iterator = eatBursts.iterator();
        boolean eating = false;
        while (iterator.hasNext()) {
            EatBurst burst = iterator.next();
            double age = (now - burst.startedAt()) / 1_000_000_000.0;
            if (age > 0.85) {
                iterator.remove();
                continue;
            }
            if (Math.hypot(x - burst.x(), y - burst.y()) < 58) {
                eating = true;
            }
        }
        return eating;
    }

    private void paintEatingMouth(Graphics2D g, FishKind kind, boolean eating) {
        if (!eating) {
            return;
        }

        int mouthSize = kind == FishKind.SHARK ? 18 : 11;
        int mouthX = kind == FishKind.SHARK ? 78 : 42;
        g.setColor(new Color(5, 8, 12, 210));
        g.fillArc(mouthX, -mouthSize / 2, mouthSize, mouthSize, 285, 150);
        g.setColor(new Color(255, 255, 255, 130));
        g.drawArc(mouthX + 2, -mouthSize / 2 + 2, mouthSize - 4, mouthSize - 4, 285, 150);
    }

    private void paintFishKind(Graphics2D g, FishKind kind) {
        if (kind == FishKind.ANGEL) {
            paintAngelfish(g);
        } else if (kind == FishKind.TETRA) {
            paintTetra(g);
        } else if (kind == FishKind.CLOWN) {
            paintClownfish(g);
        } else {
            paintShark(g);
        }
    }

    private void paintAngelfish(Graphics2D g) {
        g.setColor(new Color(255, 190, 42));
        g.fillOval(-58, -33, 116, 66);
        g.setColor(new Color(255, 222, 91, 210));
        fillTriangle(g, -12, -4, 12, -72, 30, -4);
        fillTriangle(g, -12, 4, 12, 72, 30, 4);
        g.setColor(new Color(245, 131, 31));
        fillTriangle(g, -66, 0, -103, -25, -103, 25);
        g.setColor(Color.BLACK);
        g.fillOval(36, -12, 8, 8);
        g.setColor(new Color(255, 255, 255, 90));
        g.fillOval(-18, -23, 38, 14);
    }

    private void paintTetra(Graphics2D g) {
        g.setColor(new Color(55, 211, 242));
        g.fillOval(-48, -17, 96, 34);
        g.setColor(new Color(52, 109, 255));
        g.fillOval(-8, -17, 56, 34);
        g.setColor(new Color(248, 83, 112));
        g.fillRoundRect(-40, 3, 70, 7, 8, 8);
        g.setColor(new Color(160, 245, 255));
        fillTriangle(g, -48, 0, -70, -15, -70, 15);
        g.setColor(Color.BLACK);
        g.fillOval(34, -5, 6, 6);
    }

    private void paintClownfish(Graphics2D g) {
        g.setColor(new Color(249, 115, 22));
        g.fillOval(-55, -26, 110, 52);
        g.setColor(Color.WHITE);
        g.fillRoundRect(-28, -25, 10, 50, 8, 8);
        g.fillRoundRect(16, -24, 10, 48, 8, 8);
        g.setColor(new Color(23, 23, 23, 170));
        g.drawLine(-17, -23, -17, 23);
        g.drawLine(27, -21, 27, 21);
        g.setColor(new Color(253, 186, 116));
        fillTriangle(g, -56, 0, -84, -20, -84, 20);
        g.setColor(Color.BLACK);
        g.fillOval(38, -7, 7, 7);
    }

    private void paintShark(Graphics2D g) {
        g.setColor(new Color(130, 143, 159));
        g.fillOval(-103, -34, 206, 68);
        g.setColor(new Color(91, 106, 124));
        fillTriangle(g, -40, -28, -3, -80, 24, -28);
        fillTriangle(g, -104, 0, -152, -36, -152, 36);
        g.setColor(new Color(210, 218, 226, 150));
        g.fillArc(-70, -5, 126, 44, 180, 180);
        g.setColor(Color.BLACK);
        g.fillOval(60, -12, 9, 9);
    }

    private void paintJellyfish(Graphics2D g, double seconds) {
        int x = (int) (getWidth() * 0.66 + Math.sin(seconds * 0.55) * 28);
        int y = (int) (getHeight() * 0.28 + Math.cos(seconds * 0.7) * 18);
        int alpha = 120 + (int) (60 * (Math.sin(seconds * 1.3) + 1) / 2);
        g.setColor(new Color(232, 121, 249, alpha));
        g.fillArc(x - 48, y - 34, 96, 76, 0, 180);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 6; i++) {
            int startX = x - 30 + i * 12;
            Path2D tentacle = new Path2D.Double();
            tentacle.moveTo(startX, y);
            tentacle.curveTo(startX - 14, y + 28, startX + 20, y + 48, startX + Math.sin(seconds + i) * 12, y + 76);
            g.setColor(new Color(240, 171, 252, alpha));
            g.draw(tentacle);
        }
    }

    private void paintFood(Graphics2D g) {
        long now = System.nanoTime();
        int width = getWidth();
        int height = getHeight();
        Iterator<Food> iterator = foodDrops.iterator();
        while (iterator.hasNext()) {
            Food food = iterator.next();
            double age = (now - food.startedAt()) / 1_000_000_000.0;
            double progress = age / 6.0;
            if (progress >= 1.0) {
                iterator.remove();
                continue;
            }

            double drift = Math.sin(age * 4.0 + food.size()) * 12;
            double x = food.xRatio() * width + drift;
            double y = 84 + progress * (height - 90);
            int alpha = (int) (255 * (1.0 - Math.max(0.0, progress - 0.72) / 0.28));

            FishSnapshot eater = nearestEatingFish(x, y);
            if (eater != null) {
                iterator.remove();
                registerBite(eater.x(), eater.y());
                continue;
            }

            g.setColor(new Color(255, 224, 130, Math.max(0, alpha)));
            g.fill(new Ellipse2D.Double(x - food.size() / 2.0, y - food.size() / 2.0, food.size(), food.size()));
            g.setColor(new Color(255, 152, 0, Math.max(0, alpha)));
            g.draw(new Ellipse2D.Double(x - food.size() / 2.0, y - food.size() / 2.0, food.size(), food.size()));
            paintGlow(g, x, y, food.size() * 4, new Color(255, 180, 0, Math.max(0, alpha / 3)));
        }
        paintEatBursts(g, now);
    }

    private FishSnapshot nearestEatingFish(double foodX, double foodY) {
        FishSnapshot nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (FishSnapshot snapshot : fishSnapshots) {
            double distance = Math.hypot(foodX - snapshot.x(), foodY - snapshot.y());
            if (distance < nearestDistance) {
                nearest = snapshot;
                nearestDistance = distance;
            }
        }
        return nearestDistance < 46 ? nearest : null;
    }

    private void registerBite(double x, double y) {
        eatBursts.add(new EatBurst(x, y, System.nanoTime()));
        addEvolutionEnergy(22.0);
        bitesUntilEvolution--;
        if (bitesUntilEvolution <= 0) {
            fishEvolutionStage++;
            bitesUntilEvolution = Math.max(2, 4 - Math.min(2, fishEvolutionStage));
            activeGesture = "Fish evolved: feeding stage " + fishEvolutionStage;
        } else {
            activeGesture = "Fish bite: " + bitesUntilEvolution + " bites to evolve";
        }
    }

    private void paintEatBursts(Graphics2D g, long now) {
        for (EatBurst burst : eatBursts) {
            double age = (now - burst.startedAt()) / 1_000_000_000.0;
            double progress = Math.min(1.0, age / 0.85);
            int alpha = (int) (170 * (1.0 - progress));
            int radius = (int) (14 + progress * 42);
            g.setColor(new Color(255, 236, 179, Math.max(0, alpha)));
            g.setStroke(new BasicStroke(2f));
            g.draw(new Ellipse2D.Double(burst.x() - radius / 2.0, burst.y() - radius / 2.0, radius, radius));
            g.setColor(new Color(125, 255, 214, Math.max(0, alpha / 2)));
            g.fill(new Ellipse2D.Double(burst.x() - 5, burst.y() - 5, 10, 10));
        }
    }

    private void paintCoral(Graphics2D g, double seconds) {
        int height = getHeight();
        paintCoralCluster(g, 88, height - 6, new Color(236, 72, 153, 130), 1.1, seconds);
        paintCoralCluster(g, 196, height - 4, new Color(251, 146, 60, 125), 0.9, seconds + 1);
        paintCoralCluster(g, getWidth() - 132, height - 5, new Color(217, 70, 239, 125), 1.25, seconds + 2);
        paintCoralCluster(g, getWidth() - 302, height - 4, new Color(34, 211, 238, 115), 0.95, seconds + 3);

        g.setColor(new Color(8, 16, 28, 210));
        g.fillRect(0, height - 20, getWidth(), 20);
    }

    private void paintCoralCluster(Graphics2D g, int baseX, int baseY, Color color, double scale, double seconds) {
        g.setStroke(new BasicStroke((float) (11 * scale), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(color);
        for (int i = 0; i < 5; i++) {
            double sway = Math.sin(seconds * 0.9 + i) * 7;
            int x = baseX + (int) ((i - 2) * 15 * scale);
            int height = (int) ((76 + i * 13) * scale);
            Path2D stem = new Path2D.Double();
            stem.moveTo(x, baseY);
            stem.curveTo(x - 12 + sway, baseY - height / 3.0, x + 15 + sway, baseY - height * 0.7, x + sway, baseY - height);
            g.draw(stem);
        }
    }

    private void paintHud(Graphics2D g) {
        int width = getWidth();
        g.setColor(new Color(0, 0, 0, 72));
        g.fillRect(0, 0, width, 86);
        g.setColor(new Color(103, 232, 249, 58));
        g.drawLine(0, 86, width, 86);

        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
        g.setColor(new Color(103, 232, 249));
        g.drawString("AquaSphere XR", 30, 35);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g.setColor(new Color(207, 250, 254, 175));
        g.drawString("Meta Ray-Ban Display Aquarium", 32, 58);

        drawEvolutionMeter(g, 318, 30, 236, 32);
        drawPill(g, width - 430, 24, 180, 36, "Neural Band: Connected", new Color(34, 211, 238, 46), new Color(103, 232, 249, 88));
        drawPill(g, width - 232, 24, 202, 36, activeGesture, new Color(59, 130, 246, 52), new Color(147, 197, 253, 88));
    }

    private void drawEvolutionMeter(Graphics2D g, int x, int y, int width, int height) {
        g.setColor(new Color(255, 255, 255, 20));
        g.fill(new RoundRectangle2D.Double(x, y, width, height, 16, 16));
        g.setColor(new Color(125, 255, 214, 58));
        g.draw(new RoundRectangle2D.Double(x, y, width, height, 16, 16));

        int meterWidth = (int) ((width - 12) * evolutionEnergy / 100.0);
        g.setColor(new Color(16, 185, 129, 120));
        g.fill(new RoundRectangle2D.Double(x + 6, y + 18, meterWidth, 7, 7, 7));

        String label = "Eco Gen " + evolutionGeneration + "  Fish Evo " + fishEvolutionStage + "  " + Math.round(evolutionEnergy) + "%";
        drawCentered(g, label, x, y - 1, width, 18, new Font(Font.SANS_SERIF, Font.BOLD, 11), new Color(220, 252, 231));
    }

    private void paintControls(Graphics2D g) {
        int width = getWidth();
        int height = getHeight();
        int panelWidth = Math.min(920, width - 64);
        int panelHeight = width < 820 ? 238 : 192;
        int x = (width - panelWidth) / 2;
        int y = height - panelHeight - 28;

        g.setColor(new Color(0, 0, 0, 108));
        g.fill(new RoundRectangle2D.Double(x, y, panelWidth, panelHeight, 24, 24));
        g.setColor(new Color(103, 232, 249, 62));
        g.draw(new RoundRectangle2D.Double(x, y, panelWidth, panelHeight, 24, 24));

        String[] actions = {"Thumb Tap = Feed", "Thumb Swipe = Pan Reef", "Pinch + Roll = Zoom", "Double Tap = Evolve"};
        Color[] fills = {
            new Color(6, 182, 212, 62),
            new Color(59, 130, 246, 62),
            new Color(217, 70, 239, 62),
            new Color(16, 185, 129, 62)
        };
        int gap = 12;
        int buttonWidth = (panelWidth - 56 - gap * 3) / 4;
        int buttonY = y + 22;
        if (width < 820) {
            buttonWidth = (panelWidth - 44 - gap) / 2;
        }
        for (int i = 0; i < actions.length; i++) {
            int col = width < 820 ? i % 2 : i;
            int row = width < 820 ? i / 2 : 0;
            drawButton(g, x + 22 + col * (buttonWidth + gap), buttonY + row * 48, buttonWidth, 38, actions[i], fills[i]);
        }

        String[][] cards = {
            {"Evolution", "Fish eat food  Bites evolve traits  Gen persists"},
            {"Eating", "Falling food  Chomp animation  Energy burst"},
            {"Band Controls", "Tap to select  Swipe to navigate  Roll to zoom"},
            {"Display Mode", "Transparent HUD  Low Power XR  Ray-Ban Optimized"}
        };
        int cardTop = y + (width < 820 ? 126 : 78);
        int cardWidth = (panelWidth - 56 - gap * 3) / 4;
        for (int i = 0; i < cards.length; i++) {
            drawInfoCard(g, x + 22 + i * (cardWidth + gap), cardTop, cardWidth, 82, cards[i][0], cards[i][1]);
        }
    }

    private void drawButton(Graphics2D g, int x, int y, int width, int height, String label, Color fill) {
        g.setColor(fill);
        g.fill(new RoundRectangle2D.Double(x, y, width, height, 14, 14));
        g.setColor(new Color(255, 255, 255, 48));
        g.draw(new RoundRectangle2D.Double(x, y, width, height, 14, 14));
        drawCentered(g, label, x, y + 1, width, height, new Font(Font.SANS_SERIF, Font.BOLD, 12), Color.WHITE);
    }

    private void drawInfoCard(Graphics2D g, int x, int y, int width, int height, String title, String body) {
        g.setColor(new Color(255, 255, 255, 18));
        g.fill(new RoundRectangle2D.Double(x, y, width, height, 14, 14));
        g.setColor(new Color(255, 255, 255, 35));
        g.draw(new RoundRectangle2D.Double(x, y, width, height, 14, 14));
        drawCentered(g, title, x, y + 10, width, 18, new Font(Font.SANS_SERIF, Font.BOLD, 13), new Color(103, 232, 249));
        drawWrappedCentered(g, body, x + 10, y + 36, width - 20, new Font(Font.SANS_SERIF, Font.PLAIN, 12), new Color(236, 254, 255, 220));
    }

    private void drawPill(Graphics2D g, int x, int y, int width, int height, String label, Color fill, Color stroke) {
        g.setColor(fill);
        g.fill(new RoundRectangle2D.Double(x, y, width, height, 18, 18));
        g.setColor(stroke);
        g.draw(new RoundRectangle2D.Double(x, y, width, height, 18, 18));
        drawCentered(g, label, x, y, width, height, new Font(Font.SANS_SERIF, Font.BOLD, 12), new Color(236, 254, 255));
    }

    private int controlActionAt(int pointerX, int pointerY) {
        int width = getWidth();
        int height = getHeight();
        int panelWidth = Math.min(920, width - 64);
        int panelHeight = width < 820 ? 238 : 192;
        int panelX = (width - panelWidth) / 2;
        int panelY = height - panelHeight - 28;
        int gap = 12;
        int buttonWidth = (panelWidth - 56 - gap * 3) / 4;
        int buttonY = panelY + 22;
        if (width < 820) {
            buttonWidth = (panelWidth - 44 - gap) / 2;
        }

        for (int i = 0; i < 4; i++) {
            int col = width < 820 ? i % 2 : i;
            int row = width < 820 ? i / 2 : 0;
            int buttonX = panelX + 22 + col * (buttonWidth + gap);
            int y = buttonY + row * 48;
            if (pointerX >= buttonX && pointerX <= buttonX + buttonWidth && pointerY >= y && pointerY <= y + 38) {
                return i;
            }
        }
        return -1;
    }

    private void drawCentered(Graphics2D g, String text, int x, int y, int width, int height, Font font, Color color) {
        g.setFont(font);
        g.setColor(color);
        FontMetrics metrics = g.getFontMetrics();
        int textX = x + (width - metrics.stringWidth(text)) / 2;
        int textY = y + (height - metrics.getHeight()) / 2 + metrics.getAscent();
        g.drawString(text, textX, textY);
    }

    private void drawWrappedCentered(Graphics2D g, String text, int x, int y, int width, Font font, Color color) {
        g.setFont(font);
        g.setColor(color);
        FontMetrics metrics = g.getFontMetrics();
        String[] words = text.split("  ");
        int lineY = y;
        for (String word : words) {
            int textX = x + (width - metrics.stringWidth(word)) / 2;
            g.drawString(word, textX, lineY);
            lineY += 16;
        }
    }

    private void fillTriangle(Graphics2D g, double x1, double y1, double x2, double y2, double x3, double y3) {
        Path2D triangle = new Path2D.Double();
        triangle.moveTo(x1, y1);
        triangle.lineTo(x2, y2);
        triangle.lineTo(x3, y3);
        triangle.closePath();
        g.fill(triangle);
    }

    private record Bubble(double xRatio, int size, int speed, double phase) {
    }

    private record Fish(FishKind kind, double yRatio, double duration, double offset, boolean leftward, double scale) {
    }

    private record Food(double xRatio, long startedAt, int size) {
    }

    private record FishSnapshot(double x, double y, boolean leftward, FishKind kind) {
    }

    private record EatBurst(double x, double y, long startedAt) {
    }

    private enum FishKind {
        ANGEL,
        TETRA,
        CLOWN,
        SHARK
    }
}
