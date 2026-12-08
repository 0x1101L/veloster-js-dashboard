import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import com.veloster.dashboard.engine.canvas.screen.F1WidgetScreen;
import com.veloster.dashboard.engine.canvas.core.WidgetFrame;
import com.veloster.dashboard.engine.canvas.core.WidgetRenderer;
import com.veloster.dashboard.engine.canvas.screen.WidgetCanvasAdapter;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.core.*; import com.veloster.dashboard.engine.canvas.material.*; import com.veloster.dashboard.engine.canvas.style.*; import com.veloster.dashboard.engine.canvas.widget.*; import com.veloster.dashboard.engine.canvas.renderer.*; import com.veloster.dashboard.engine.canvas.screen.*; import com.veloster.dashboard.engine.canvas.tree.*; import com.veloster.dashboard.engine.canvas.layout.*;
import com.veloster.dashboard.engine.canvas.screen.F1WidgetScreenFactory;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JComboBox;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

/** Isolated synthetic preview with an opt-in to the app's independent widget engine. */
final class WidgetStudioPanel extends JPanel {
    private final PreviewSurface surface = new PreviewSurface();
    private final JSlider rpm = new JSlider(0, 9000, 6420);
    private final JLabel value = new JLabel("RPM 6420 · 합성 입력", SwingConstants.CENTER);
    private String rpmStatus = "normal";
    private final JComboBox<String> material = new JComboBox<String>(new String[]{"Flat", "MaterialAuto", "LiquidGlass"});
    private final JComboBox<String> gauge = new JComboBox<String>(new String[]{"Arc", "Linear"});
    private final JComboBox<String> screenMode = new JComboBox<String>(new String[]{"F1", "Overview", "Gauge", "Graph", "Media", "Diagnostics"});

    WidgetStudioPanel() {
        super(new BorderLayout(0, 8));
        setOpaque(false);
        value.setForeground(new Color(0xffd08a));
        rpm.setOpaque(false);
        rpm.setPaintTicks(true);
        rpm.setMajorTickSpacing(3000);
        rpm.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
        add(surface, BorderLayout.CENTER);
        JPanel controls = new JPanel(new BorderLayout(8, 0));
        controls.setOpaque(false);
        controls.add(value, BorderLayout.WEST);
        controls.add(rpm, BorderLayout.CENTER);
        JPanel selectors = new JPanel(new GridLayout(1, 3, 8, 0));
        selectors.setOpaque(false);
        selectors.add(material); selectors.add(gauge); selectors.add(screenMode);
        JPanel footer = new JPanel(new BorderLayout(0, 4)); footer.setOpaque(false);
        footer.add(selectors, BorderLayout.NORTH); footer.add(controls, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);
        ActionListener selection = new ActionListener() {
            @Override public void actionPerformed(ActionEvent event) {
                surface.setSelection((String) material.getSelectedItem(), (String) gauge.getSelectedItem(), (String) screenMode.getSelectedItem());
            }
        };
        material.addActionListener(selection); gauge.addActionListener(selection); screenMode.addActionListener(selection);
        rpm.addChangeListener(new ChangeListener() {
            @Override public void stateChanged(ChangeEvent event) {
                surface.setFrame(rpm.getValue(), rpmStatus);
                value.setText("RPM " + rpm.getValue() + " · 합성 입력");
            }
        });
        setPreferredSize(new Dimension(800, 500));
    }

    void setRpmStatus(String status) {
        if (!"normal".equals(status) && !"missing".equals(status) && !"stale".equals(status))
            throw new IllegalArgumentException("unsupported synthetic RPM status: " + status);
        rpmStatus = status;
        surface.setFrame(rpm.getValue(), rpmStatus);
    }

    void setMaterialMode(String mode) { select(material, mode); }
    void setGaugeVariant(String mode) { select(gauge, mode); }
    void setScreenMode(String mode) { select(screenMode, mode); }
    private static void select(JComboBox<String> box, String value) {
        for (int i = 0; i < box.getItemCount(); i++) if (box.getItemAt(i).equals(value)) { box.setSelectedIndex(i); return; }
        throw new IllegalArgumentException("unsupported selection: " + value);
    }

    private static final class PreviewSurface extends JPanel {
        private final Paint drawPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final FlatMaterial flatMaterial = new FlatMaterial();
        private final MaterialAutoMaterial autoMaterial = new MaterialAutoMaterial();
        private final LiquidGlassMaterial glassMaterial = new LiquidGlassMaterial();
        private final CanvasWidgetEngine flatEngine = new CanvasWidgetEngine(flatMaterial);
        private final CanvasWidgetEngine autoEngine = new CanvasWidgetEngine(autoMaterial);
        private final CanvasWidgetEngine glassEngine = new CanvasWidgetEngine(glassMaterial);
        private final WidgetCanvasAdapter flatAdapter = new WidgetCanvasAdapter(flatMaterial);
        private final WidgetCanvasAdapter autoAdapter = new WidgetCanvasAdapter(autoMaterial);
        private final WidgetCanvasAdapter glassAdapter = new WidgetCanvasAdapter(glassMaterial);
        private String material = "Flat", gauge = "Arc", screenMode = "F1";
        private final WidgetRenderer.Node screen = F1WidgetScreen.create();
        private int rpm = 6420;
        private String rpmStatus = "normal";

        PreviewSurface() {
            setOpaque(true); setBackground(new Color(0xff10151c));
            Bitmap backdrop = Bitmap.createBitmap(800, 480, Bitmap.Config.ARGB_8888);
            int[] pixels = new int[800 * 480];
            for (int y = 0; y < 480; y++) for (int x = 0; x < 800; x++)
                pixels[y * 800 + x] = 0xff000000 | ((20 + x * 50 / 800) << 16) | ((35 + y * 65 / 480) << 8) | (80 + (x + y) * 65 / 1280);
            backdrop.setPixels(pixels, 0, 800, 0, 0, 800, 480);
            glassMaterial.setBackdrop(backdrop, 12);
        }
        void setSelection(String m, String g, String s) { material = m; gauge = g; screenMode = s; repaint(); }
        void setFrame(int next, String status) { rpm = next; rpmStatus = status; repaint(); }

        private WidgetNode scene() {
            int index = "F1".equals(screenMode) ? 0 : "Overview".equals(screenMode) ? 1 : "Gauge".equals(screenMode) ? 2 : "Graph".equals(screenMode) ? 3 : "Media".equals(screenMode) ? 4 : 5;
            float offset = index * 7;
            WidgetStyle card = WidgetStyle.of(0xcc1c2a39, 0xff54738b, 16, 2);
            WidgetStyle text = WidgetStyle.of(0, 0, 0xffe1edf2, 0, 0);
            GaugeStyle gaugeStyle = "Linear".equals(gauge) ? GaugeStyle.linear() : GaugeStyle.dashboard();
            return WidgetNode.of("box", new BoxWidget(16, 16, 768, 448), card,
                WidgetNode.of("text", new TextWidget(40, 58, "title", screenMode.toUpperCase() + " · SYNTHETIC", 25), text),
                WidgetNode.gauge(new GaugeWidget(45 + offset, 90, 260, 185, rpm, 0, 9000, "RPM", rpmStatus), gaugeStyle),
                WidgetNode.graph(new GraphWidget(335, 95 + offset, 405, 145, new float[]{0,1,2,3,4,5}, new float[]{22,48,35,70,52,82}, null), GraphStyle.of(0xff14202b, 0xff7edaf5, 0xff304657, 0, 100, 3)),
                WidgetNode.media(new MediaWidget(40, 300, 305, 100, "Synthetic track", "Studio sample", "playing"), MediaStyle.of(0xff24384a, 0xffe1edf2, 0xffa3b8c7, 0x88000000, 10, 12)),
                WidgetNode.control(new ControlWidget(370, 325, 145, 52, "PLAY / PAUSE", "play", true, false), ControlStyle.of(0xff355f72, 0xff78a9bb, 0xffffffff, 0xff333333, 0xff888888, 8, 14)),
                WidgetNode.shiftIndicator(new ShiftIndicatorWidget(540, 310, 195, 62, 9, false, false, 6500), ShiftIndicatorStyle.dashboard()));
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (getWidth() <= 0 || getHeight() <= 0) return;
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.scale(getWidth() / 800.0, getHeight() / 480.0);
            Bitmap bitmap = Bitmap.createBitmap(800, 480, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            long now = "normal".equals(rpmStatus) || "missing".equals(rpmStatus) ? 1100 : 5000;
            WidgetFrame frame = new WidgetFrame(800, 480, 1000, now, rpm, rpmStatus,
                    "Synthetic track", "sample-album-art");
            if (!"Flat".equals(material) || !"Arc".equals(gauge) || !"F1".equals(screenMode)) {
                CanvasWidgetEngine engine = "MaterialAuto".equals(material) ? autoEngine : "LiquidGlass".equals(material) ? glassEngine : flatEngine;
                engine.drawTree(canvas, scene(), drawPaint);
            } else if (Boolean.getBoolean("dashboard.widget.f1.factory")) {
                WidgetNode tree = F1WidgetScreenFactory.create(800, 480,
                        System.getProperty("dashboard.widget.speed", "0"),
                        System.getProperty("dashboard.widget.gear", "N"), rpm, rpmStatus);
                flatEngine.drawTree(canvas, tree, drawPaint);
            } else {
                flatAdapter.draw(canvas, frame, screen, drawPaint);
            }
            int[] pixels = new int[800 * 480];
            bitmap.getPixels(pixels, 0, 800, 0, 0, 800, 480);
            java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(800, 480,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB);
            image.setRGB(0, 0, 800, 480, pixels, 0, 800);
            g.drawImage(image, 0, 0, 800, 480, null);
            g.dispose();
        }
    }
}
