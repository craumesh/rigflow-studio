package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import java.awt.EventQueue;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.UIManager;
import com.ownProject.rigflow.editor.launcher.internal.CreateLauncherTask;
import com.ownProject.rigflow.editor.launcher.internal.LauncherPlatform;

public final class LookAndFeelSetupTask
implements Runnable {
    @Override
    public final void run() {
        String lookAndFeelClassName = Launcher.options.lookAndFeel;
        if (lookAndFeelClassName != null && lookAndFeelClassName.equalsIgnoreCase("windows")) {
            lookAndFeelClassName = "com.sun.java.swing.plaf.windows.WindowsLookAndFeel";
        }
        if (lookAndFeelClassName != null && lookAndFeelClassName.equalsIgnoreCase("nimbus")) {
            lookAndFeelClassName = "javax.swing.plaf.nimbus.NimbusLookAndFeel";
        }
        if (!(lookAndFeelClassName == null || lookAndFeelClassName.equals("com.sun.java.swing.plaf.windows.WindowsLookAndFeel") || lookAndFeelClassName.equals("javax.swing.plaf.nimbus.NimbusLookAndFeel"))) {
            lookAndFeelClassName = null;
        }
        if (lookAndFeelClassName != null) {
            lookAndFeelClassName = Launcher.tryLookAndFeel(lookAndFeelClassName);
        }
        if (lookAndFeelClassName == null) {
            lookAndFeelClassName = Launcher.tryLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        }
        if (lookAndFeelClassName == null) {
            lookAndFeelClassName = Launcher.tryLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        }
        if (lookAndFeelClassName == null) {
            lookAndFeelClassName = Launcher.tryLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
        }
        if (lookAndFeelClassName == null) {
            lookAndFeelClassName = Launcher.tryLookAndFeel("com.sun.java.swing.plaf.windows.WindowsLookAndFeel");
        }
        if (Boolean.getBoolean("rigflow.test.logLookAndFeel")) {
            // Test switch: the smoke tests read which look and feel --laf selected from rigflow.log.
            System.out.println("Look and feel: " + UIManager.getLookAndFeel().getClass().getName());
        }
        UIManager.put("OptionPane.messageFont", new JLabel().getFont().deriveFont(11.0f * LauncherPlatform.uiScale));
        UIManager.put("OptionPane.buttonFont", new JButton().getFont().deriveFont(12.0f * LauncherPlatform.uiScale));
        EventQueue.invokeLater(new CreateLauncherTask(this));
    }
}

