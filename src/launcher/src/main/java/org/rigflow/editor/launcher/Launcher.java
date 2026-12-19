package org.rigflow.editor.launcher;

import org.rigflow.editor.launcher.internal.ColorGradient;
import org.rigflow.editor.launcher.internal.EditorLaunchTask;
import org.rigflow.editor.launcher.internal.HoverButtonImage;
import org.rigflow.editor.launcher.internal.LaunchVersionTask;
import org.rigflow.editor.launcher.internal.LauncherErrorHandler;
import org.rigflow.editor.launcher.internal.LauncherFontInputStream;
import org.rigflow.editor.launcher.internal.LauncherOptions;
import org.rigflow.editor.launcher.internal.LauncherPanelWidget;
import org.rigflow.editor.launcher.internal.LauncherPlatform;
import org.rigflow.editor.launcher.internal.LauncherProgressAnimationTask;
import org.rigflow.editor.launcher.internal.LauncherTimerTask;
import org.rigflow.editor.launcher.internal.LauncherButton;
import org.rigflow.editor.launcher.internal.LauncherWindow;
import org.rigflow.editor.launcher.internal.LookAndFeelSetupTask;
import org.rigflow.editor.launcher.internal.NineSliceImage;
import org.rigflow.editor.launcher.internal.ProgressBarWidget;
import org.rigflow.editor.launcher.internal.ProgressFrameImage;
import org.rigflow.editor.launcher.internal.RetryButton;
import org.rigflow.editor.launcher.internal.ShowLauncherWindowTask;
import org.rigflow.editor.launcher.internal.SingleInstanceLock;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.RenderingHints;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;
import java.util.zip.ZipFile;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.UIManager;

/**
 * RigFlow Desktop Launcher.
 *
 * Initializes the native runtime environment, acquires single-instance IPC lock,
 * renders the splash window, and launches the local RigFlow Editor archive.
 */
public final class Launcher
extends JPanel {
    private static final Color progressGradientStart;
    private static final Color progressGradientEnd;
    private static final ColorGradient progressGradient;
    private static final Color progressColor;
    private static final Color progressHighlightColor;
    public static Launcher instance;
    public static LauncherOptions options;
    public static Class editorClass;
    public static String launchVersion;
    private int panelWidth;
    private int panelHeight;
    public JFrame window;
    private Image backgroundImage;
    private LauncherButton retryButton;
    private LauncherButton closeButton;
    public boolean retryEnabled;
    public boolean progressVisible;
    public boolean controlsVisible = true;
    public volatile String launchStatus;
    public volatile boolean indeterminateProgress;
    public volatile float progress;
    private boolean animationForward = true;
    private float displayedProgress;
    private boolean launchStarted;
    public boolean editorLaunchStarted;
    public float animationTime;
    public int animationPhase = 1;
    private String caption;
    private String primaryText;
    private String secondaryText;
    private String statusText = "";
    public volatile String currentVersion;
    public final Timer timer = new Timer("LauncherTimer", true);
    public boolean timerClosed;
    private TimerTask scheduledTask;
    private Font uiFont;
    public NineSliceImage buttonUpImage;
    public NineSliceImage buttonHoverImage;
    public NineSliceImage buttonDownImage;
    private NineSliceImage progressFrameImage;
    public FontMetrics fontMetrics;
    public int fontAscent;
    private int lineSpacing;
    private int footerHeight;
    private int footerTop;
    public int frameInsetX;
    public int frameInsetY;
    private int statusYOffset;

    public Launcher() {
        super(null);
        instance = this;

        if (Launcher.options.printVersion) {
            System.out.println("Rigflow Launcher 1.0.0");
            System.out.println("RigFlow");
            System.out.println(System.getProperty("os.name") + " " + System.getProperty("os.arch") + " " + System.getProperty("os.version"));
            Launcher.options.commandLineMode = true;
        }

        if (!GraphicsEnvironment.isHeadless()) {
            GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
            if (ge == null) {
                Launcher.logError("Invalid local graphics environment.", null);
            } else {
                GraphicsDevice gd = ge.getDefaultScreenDevice();
                if (gd == null) {
                    Launcher.logError("Invalid default screen device.", null);
                } else {
                    GraphicsConfiguration gc = gd.getDefaultConfiguration();
                    if (gc == null) {
                        Launcher.logError("Invalid default screen device configuration.", null);
                    } else if (gc.getDefaultTransform() == null) {
                        Launcher.logError("Invalid default screen device transform.", null);
                    }
                }
            }
        }

        this.backgroundImage = LauncherPlatform.uiScale >= 2.0f
            ? this.loadImage("bg-2.png")
            : (LauncherPlatform.uiScale >= 1.0f ? this.loadImage("bg-1.5.png") : this.loadImage("bg-1.png"));

        FileInputStream fontStream = null;
        try {
            File codeSource = new File(SingleInstanceLock.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            fontStream = new LauncherFontInputStream(this, codeSource.getParent() + "/fonts/NotoSans-Regular.ttf");
            this.uiFont = Font.createFont(0, fontStream).deriveFont(Math.max(15.0f, 14.0f * LauncherPlatform.uiScale));
        } catch (Throwable ignored) {
        } finally {
            if (fontStream != null) {
                try {
                    fontStream.close();
                } catch (IOException ignored) {
                }
            }
        }
        if (this.uiFont == null) {
            this.uiFont = new Font("SansSerif", 0, Math.round(Math.max(15.0f, 14.0f * LauncherPlatform.uiScale)));
        }

        this.buttonUpImage = new LauncherPanelWidget(this, "up");
        this.buttonHoverImage = new HoverButtonImage(this, "over");
        this.buttonDownImage = new NineSliceImage(this, "down");
        this.progressFrameImage = new ProgressFrameImage(this, "progress");
        this.closeButton = new ProgressBarWidget(this, "Close", 319, 283, 57, 23);
        this.retryButton = new RetryButton(this, "Retry", 256, 283, 57, 23);

        this.panelWidth = Math.round(402.0f * LauncherPlatform.uiScale);
        this.panelHeight = Math.round(402.0f * LauncherPlatform.uiScale);
        this.setMinimumSize(new Dimension(this.panelWidth, this.panelHeight));
        this.setPreferredSize(new Dimension(this.panelWidth, this.panelHeight));
        this.setMaximumSize(new Dimension(this.panelWidth, this.panelHeight));
        this.setSize(this.panelWidth, this.panelHeight);

        this.currentVersion = "1.0.0";

        if (!Launcher.options.printVersion && !Launcher.options.mcpStdioMode) {
            System.out.println(System.getProperty("os.name") + " " + System.getProperty("os.arch") + " " + System.getProperty("os.version"));
        }

        if (!Launcher.options.commandLineMode) {
            try {
                this.window = new LauncherWindow(this, "Rigflow");
            } catch (Throwable throwable) {
                this.showFatalError("Unable to create window:", throwable, "Error creating window", "Unable to create launcher window.");
            }
            ArrayList<Image> icons = new ArrayList<Image>();
            icons.add(this.loadImage("icon128.png"));
            icons.add(this.loadImage("icon32.png"));
            icons.add(this.loadImage("icon16.png"));
            this.window.setIconImages(icons);
            this.window.setDefaultCloseOperation(2);
            this.window.setUndecorated(true);
            this.window.setResizable(false);
            this.window.getContentPane().add(this);
            this.window.pack();
            Dimension frameSize = this.getSize();
            Dimension contentSize = this.window.getContentPane().getSize();
            this.frameInsetX = frameSize.width - contentSize.width;
            this.frameInsetY = frameSize.height - contentSize.height;
            if (frameSize.width < this.panelWidth || frameSize.height < this.panelHeight
                || contentSize.width < this.panelWidth || contentSize.height < this.panelHeight) {
                this.window.setSize(this.panelWidth, this.panelHeight);
            }
            try {
                this.window.setLocationRelativeTo(null);
            } catch (Throwable ignored) {
            }
        }

        this.setStatus(null, null, "Starting Rigflow " + this.currentVersion + "...");
        this.startProgressAnimation();
        EventQueue.invokeLater(new ShowLauncherWindowTask(this));
        this.launchLocalEditor();
    }

    public final void launchLocalEditor() {
        String version = this.currentVersion != null ? this.currentVersion : "1.0.0";
        File editorJar = resolveLocalEditorJar();
        if (editorJar == null || !isValidEditorArchive(editorJar)) {
            Launcher.logError("Local RigFlow editor archive not found for version: " + version);
            if (Launcher.options.commandLineMode || Launcher.options.testMode) {
                System.exit(1);
            }
            this.setStatus("RigFlow editor archive not found.", "Expected rigflow.jar next to the launcher.", "Please reinstall RigFlow.", 0);
            this.showErrorState(true);
            return;
        }
        this.queueVersionLaunch(version, editorJar.length());
    }

    private File resolveLocalEditorJar() {
        try {
            File launcherDir = new File(Launcher.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParentFile();
            File siblingJar = new File(launcherDir, "rigflow.jar");
            if (siblingJar.isFile() && siblingJar.length() > 0L) {
                return siblingJar;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean isValidEditorArchive(File archiveFile) {
        ZipFile zip = null;
        try {
            zip = new ZipFile(archiveFile);
            return zip.getEntry("org/rigflow/editor/Editor.class") != null;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (zip != null) {
                try {
                    zip.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    @Override
    protected final void paintComponent(Graphics graphics) {
        Graphics2D g2 = (Graphics2D)graphics;
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_GASP);
        g2.drawImage(this.backgroundImage, 0, 0, this.scaleX(402), this.scaleY(402), null);
        if (this.uiFont != null) {
            g2.setFont(this.uiFont);
        }
        if (this.fontMetrics == null) {
            this.fontMetrics = g2.getFontMetrics();
            this.fontAscent = this.fontMetrics.getAscent();
            this.lineSpacing = this.scaleY(8.0f);
            this.footerHeight = this.scaleY(86.0f);
            this.footerTop = this.panelHeight - 1 - this.footerHeight;
        }
        Color mutedColor = Color.LIGHT_GRAY;
        Color textColor = Color.WHITE;
        g2.setColor(mutedColor);
        // The background artwork already renders the [R] RIGFLOW mark on the left side of the footer;
        // render the version string cleanly right-aligned on a single baseline without overlapping or wrapping.
        String footerVersion = "Version 1.0.0";
        int footerVersionWidth = this.fontMetrics.stringWidth(footerVersion);
        int footerX = this.panelWidth - this.scaleX(22.0f) - footerVersionWidth;
        int footerBaselineY = this.footerTop + (this.footerHeight + this.fontAscent - this.fontMetrics.getDescent()) / 2;
        g2.drawString(footerVersion, footerX, footerBaselineY);
        if (this.controlsVisible) {
            this.retryButton.visible = this.retryEnabled;
            this.closeButton.visible = true;
        } else {
            this.retryButton.visible = false;
            this.closeButton.visible = false;
        }
        this.retryButton.paint(g2);
        this.closeButton.paint(g2);
        if (this.progressVisible) {
            int barX = this.scaleX(27.0f);
            int barY = this.scaleY(264.0f);
            int barW = this.scaleX(348.0f);
            int barH = this.scaleY(3.0f);
            this.progressFrameImage.draw(g2, barX - 1, barY - 1, barW + 2, barH + 2);
            boolean indeterminate = this.indeterminateProgress;
            float progressValue = this.progress;
            if (indeterminate || progressValue != 1.0f) {
                float pulsePhase = 1.0f - (this.animationTime * 0.7f - 0.45f) % 1.0f;
                float gradientPosition = pulsePhase < 0.5f ? pulsePhase / 0.5f : LauncherPlatform.interpolateEaseIn(0.0f, 1.0f, 1.0f - (pulsePhase - 0.5f) / 0.5f);
                gradientPosition = LauncherPlatform.interpolateEaseOut(0.0f, 1.0f, gradientPosition);
                g2.setColor((Color)progressGradient.colors.get((int)(gradientPosition * 255.0f + 0.5f)));
            } else {
                g2.setColor(progressColor);
            }
            if (indeterminate) {
                g2.fillRect(barX, barY, barW, barH);
            } else {
                this.displayedProgress = this.launchStarted
                    ? progressValue
                    : LauncherPlatform.approach(this.displayedProgress, progressValue, 0.05f, 4.0f, progressValue > 0.99f ? 0.05f : 0.25f, 1.0f / (float)(Launcher.options.commandLineMode ? 15 : 60));
                g2.fillRect(barX, barY, (int)((float)barW * this.displayedProgress), barH);
                g2.setColor(progressColor);
                g2.fillRect(barX + (int)((float)barW * this.displayedProgress) - 1, barY, 1, barH);
            }
            if (indeterminate || progressValue != 1.0f) {
                float sweepPhase = (this.animationTime * 0.7f + 1.0f) % 1.0f;
                if (!(this.animationPhase != 1 || indeterminate && (int)(this.animationTime * 0.7f + 1.0f) % 2 != 0)) {
                    sweepPhase = 1.0f - sweepPhase;
                }
                float easedSweep = LauncherPlatform.interpolateEaseInOut(0.0f, 1.0f, sweepPhase);
                progressValue = (float)barW / 3.0f * (indeterminate ? sweepPhase : this.displayedProgress);
                int highlightWidth = (int)(progressValue * (easedSweep < 0.5f ? easedSweep / 0.5f : 1.0f - (easedSweep - 0.5f) / 0.5f));
                float fillFactor = indeterminate ? 1.0f : this.displayedProgress;
                int highlightX = (int)((float)barW * fillFactor * easedSweep - (float)((int)((float)highlightWidth * 0.34f)));
                if (highlightWidth == 0 && highlightX > 0 && highlightX < (int)((float)barW * fillFactor - 1.0f)) {
                    highlightWidth = 1;
                }
                g2.setColor(progressHighlightColor);
                g2.fillRect(barX + highlightX, barY, highlightWidth, barH);
            }
        }
        int statusY = this.scaleY(244 + this.statusYOffset);
        if (this.caption != null) {
            g2.setColor(mutedColor);
            int w = this.fontMetrics.stringWidth(this.caption);
            g2.drawString(this.caption, (this.panelWidth - w) / 2, statusY - (this.lineSpacing + this.fontAscent) * 3);
        }
        g2.setColor(textColor);
        if (this.primaryText != null) {
            int w = this.fontMetrics.stringWidth(this.primaryText);
            g2.drawString(this.primaryText, (this.panelWidth - w) / 2, statusY - (this.lineSpacing + this.fontAscent << 1));
        }
        if (this.secondaryText != null) {
            int w = this.fontMetrics.stringWidth(this.secondaryText);
            g2.drawString(this.secondaryText, (this.panelWidth - w) / 2, statusY - (this.lineSpacing + this.fontAscent));
        }
        g2.setColor(this.progressVisible ? mutedColor : textColor);
        int statusW = this.statusText.indexOf(37) != -1 && this.statusText.contains("Loading")
            ? this.fontMetrics.stringWidth(this.statusText.replaceAll("[0-9]+\\%$", "") + "99%")
            : this.fontMetrics.stringWidth(this.statusText);
        g2.drawString(this.statusText, (this.panelWidth - statusW) / 2, statusY);
    }

    public final int scaleX(float value) {
        return Math.round(value * LauncherPlatform.uiScale);
    }

    public final int scaleY(float value) {
        return Math.round(value * LauncherPlatform.uiScale);
    }

    public final void cancelScheduledTask() {
        synchronized (this.timer) {
            if (this.timerClosed) {
                return;
            }
            if (this.scheduledTask != null) {
                this.scheduledTask.cancel();
                this.scheduledTask = null;
            }
        }
    }

    public final void scheduleTask(Runnable runnable, int delayMillis, int periodMillis) {
        synchronized (this.timer) {
            if (this.timerClosed) {
                return;
            }
            this.cancelScheduledTask();
            this.scheduledTask = new LauncherTimerTask(this, runnable);
            if (periodMillis != 0) {
                this.timer.schedule(this.scheduledTask, delayMillis, (long)periodMillis);
            } else {
                this.timer.schedule(this.scheduledTask, delayMillis);
            }
        }
    }

    public final void setStatus(String primary, String secondary, String status) {
        this.setStatus(primary, secondary, status, 0);
    }

    public final void setStatus(String primary, String secondary, String status, int verticalOffset) {
        if (status == null) {
            throw new IllegalArgumentException("status cannot be null.");
        }
        this.caption = null;
        this.primaryText = primary;
        this.secondaryText = secondary;
        this.statusText = status;
        this.statusYOffset = verticalOffset;
    }

    public final void showErrorState(boolean retryMode) {
        this.cancelScheduledTask();
        this.progressVisible = false;
        this.retryEnabled = retryMode;
        this.repaint();
    }

    public final void startProgressAnimation() {
        this.retryEnabled = false;
        this.progressVisible = true;
        if (!this.indeterminateProgress) {
            this.progress = 0.0f;
            this.animationForward = true;
        }
        this.indeterminateProgress = true;
        float framesPerSecond = Launcher.options.commandLineMode ? 15.0f : 60.0f;
        this.scheduleTask(new LauncherProgressAnimationTask(this, framesPerSecond), 0, (int)(1.0f / framesPerSecond * 1000.0f));
    }

    public final void advanceProgressAnimation(float framesPerSecond) {
        if (this.indeterminateProgress) {
            this.progress += 1.0f / framesPerSecond;
        }
        float previousPhase = this.animationTime * 0.7f;
        this.animationTime += 1.0f / framesPerSecond * (this.animationForward ? 1.6f : 0.8f);
        float currentPhase = this.animationTime * 0.7f;
        int phaseLength = this.animationForward ? 3 : 1;
        if (previousPhase - previousPhase % (float)phaseLength != currentPhase - currentPhase % (float)phaseLength) {
            this.animationForward = !this.animationForward;
        }
    }

    public final String formatVersion(String version) {
        if (version == null || version.length() == 0) {
            return "";
        }
        return "Rigflow " + version;
    }

    public final void queueVersionLaunch(String version, long expectedLength) {
        if (version == null) {
            throw new IllegalArgumentException("Version cannot be null.");
        }
        if (EventQueue.isDispatchThread()) {
            this.launchVersion(version, expectedLength);
            return;
        }
        EventQueue.invokeLater(new LaunchVersionTask(this, version, expectedLength));
    }

    public final void launchVersion(String version, long expectedLength) {
        if (this.launchStarted) {
            return;
        }
        File editorJar = this.resolveLocalEditorJar();
        if (editorJar == null || !isValidEditorArchive(editorJar)) {
            this.showFatalError("Unable to locate valid RigFlow editor archive.", null, "Editor Not Found", "Could not find a valid RigFlow editor archive.");
            return;
        }
        long actualLength = expectedLength != 0L ? expectedLength : editorJar.length();
        this.launchStarted = true;
        String displayVersion = this.formatVersion(version);
        String statusPrefix = "Loading: " + displayVersion + "... ";
        this.setStatus(null, null, statusPrefix);
        this.indeterminateProgress = false;
        this.progress = 0.0f;
        this.animationTime = 0.0f;
        this.animationForward = true;
        long startTime = System.currentTimeMillis();
        this.scheduleTask(new EditorLaunchTask(this, version, startTime, statusPrefix, displayVersion, editorJar, actualLength), 0, 16);
    }

    private void showFatalError(String logMessage, Throwable error, String title, String message) {
        Launcher.logError(logMessage, error);
        JOptionPane.showMessageDialog(null, message, title, 0);
        Runtime.getRuntime().halt(1);
    }

    public final Image loadImage(String resourceName) {
        URL resource = this.getClass().getResource("/launcher/" + resourceName);
        if (resource == null) {
            throw new RuntimeException("Image not found: " + resourceName);
        }
        return new ImageIcon(resource).getImage();
    }

    public static void logInfo(String message) {
        System.out.println(message);
    }

    public static void logWarning(String message) {
        System.out.println("WARNING: " + message);
    }

    public static void logError(String message) {
        Launcher.logError(message, null);
    }

    public static void logError(String message, Throwable error) {
        System.out.println("ERROR: " + message);
        if (error != null) {
            error.printStackTrace(System.out);
        }
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.net.preferIPv4Stack", "true");
        System.setProperty("sun.java2d.d3d", "false");
        System.setProperty("sun.java2d.opengl", "false");
        System.setProperty("sun.java2d.noddraw", "true");
        System.setProperty("sun.java2d.uiScale", "1");
        // LWJGL's FFM memory backend (the app jar's Java 25 classes). Without it LWJGL takes sun.misc.Unsafe on JDK 25,
        // which warns. Set before the editor loads LWJGL (its Configuration reads the value once); -D still overrides it.
        if (System.getProperty("org.lwjgl.system.memoryBackend") == null) {
            System.setProperty("org.lwjgl.system.memoryBackend", "ffm");
        }
        for (String arg : args) {
            if (!arg.equals("--check")) continue;
            InputStream inputStream = Launcher.class.getResourceAsStream("/launcher/bg-1.png");
            if (inputStream == null || inputStream.read() != 137 || inputStream.read() != 80 || inputStream.read() != 78 || inputStream.read() != 71) {
                throw new RuntimeException("Missing or invalid launcher splash resource.");
            }
            inputStream.close();
            return;
        }
        options = new LauncherOptions(args);
        if (Launcher.options.projectPath != null) {
            SingleInstanceLock.acquire(Launcher.options.projectPath);
            SingleInstanceLock.release();
        }
        if (!Launcher.options.printVersion) {
            LauncherErrorHandler.install(Launcher.options.mcpStdioMode);
        }
        if (!GraphicsEnvironment.isHeadless()) {
            GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration().getDefaultTransform();
        }
        EventQueue.invokeLater(new LookAndFeelSetupTask());
    }

    public static String tryLookAndFeel(String className) {
        try {
            UIManager.setLookAndFeel(className);
            new JTextField("test");
            return className;
        } catch (Throwable ignored) {
            return null;
        }
    }

    static {
        progressGradientStart = new Color(3768240);
        progressGradientEnd = new Color(2713493);
        progressGradient = new ColorGradient(progressGradientStart, progressGradientEnd);
        progressColor = new Color(4106741);
        progressHighlightColor = new Color(7388923);
    }
}
