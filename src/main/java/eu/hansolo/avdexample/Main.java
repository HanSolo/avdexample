package eu.hansolo.avdexample;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;


public class Main {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    private static final String            JAR_FILE_URL       = "https://github.com/HanSolo/avdexample/raw/main/resources/avdlogger-1.0-all.jar";
    private static final String            JAR_FILENAME       = "avdlogger-1.0-all.jar";
    private static final String            DYNAMIC_CLASS_NAME = "eu.hansolo.avdlogger.LogService";

    private              JLabel            label;
    private              JLabel            timeLabel;
    private              JButton           loadButton;
    private              JButton           invokeButton;
    private              JPanel            pane;
    private              JFrame            frame;
    private              Class<?>          dynamicClass;
    private              Method            infoLogMethod;
    private              Timer             timer;


    public Main() {
        init();

        registerListeners();

        frame.setVisible(true);

        this.timer.start();
    }

    private void init() {
        this.label = new JLabel("Dynamic Java");
        this.label.setAlignmentX(Component.CENTER_ALIGNMENT);

        this.timeLabel = new JLabel(FORMATTER.format(LocalDateTime.now()));
        this.timeLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        this.loadButton = new JButton("Load JAR");
        this.loadButton.setEnabled(false);

        this.invokeButton = new JButton("Invoke Method");
        this.invokeButton.setEnabled(false);

        JPanel hBox = new JPanel();
        hBox.setLayout(new BoxLayout(hBox, BoxLayout.X_AXIS));
        hBox.add(loadButton);
        hBox.add(Box.createRigidArea(new Dimension(10, 0)));
        hBox.add(Box.createHorizontalGlue());
        hBox.add(Box.createRigidArea(new Dimension(10, 0)));
        hBox.add(this.invokeButton);

        JPanel vBox = new JPanel();
        vBox.setLayout(new BoxLayout(vBox, BoxLayout.Y_AXIS));
        vBox.add(this.label);
        vBox.add(Box.createRigidArea(new Dimension(0, 10)));
        vBox.add(this.timeLabel);
        vBox.add(Box.createRigidArea(new Dimension(0, 30)));
        vBox.add(hBox);

        this.pane = new JPanel();
        this.pane.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        this.pane.setLayout(new BorderLayout(0, 0));
        this.pane.add(vBox, BorderLayout.CENTER);

        this.timer = new Timer(1000, evt -> timeLabel.setText(FORMATTER.format(LocalDateTime.now())));

        this.frame = new JFrame("AVD Example");
        frame.setLayout(new BorderLayout());
        frame.add(pane, BorderLayout.CENTER);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(290, 180);
        frame.setLocationRelativeTo(null);

        fetchJarIfNeeded();
    }

    private void registerListeners() {
        this.loadButton.addActionListener(evt -> this.addDependency());

        this.invokeButton.addActionListener(evt -> this.callMethodFromVulnerableDependency("Log Message from AVD Example at " + FORMATTER.format(LocalDateTime.now())));

        this.frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent evt) {
                try {
                    new File(getDependencyPath()).delete();
                } catch (Exception e) {}
                evt.getWindow().dispose();
            }
        });
    }

    private void fetchJarIfNeeded() {
        final String  dependencyPath = getDependencyPath();
        final boolean jarFileExists  = new File(dependencyPath).exists();
        if (jarFileExists) {
            this.loadButton.setEnabled(true);
        } else {
            try (BufferedInputStream in = new BufferedInputStream(new URL(JAR_FILE_URL).openStream()); FileOutputStream fileOutputStream = new FileOutputStream(dependencyPath)) {
                byte dataBuffer[] = new byte[1024];
                int  bytesRead;
                while ((bytesRead = in.read(dataBuffer, 0, 1024)) != -1) {
                    fileOutputStream.write(dataBuffer, 0, bytesRead);
                }
                this.loadButton.setEnabled(true);
            } catch (IOException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    private String getDependencyPath() {
        final String localPath = new File(Main.class.getProtectionDomain().getCodeSource().getLocation().getPath()).getParent();
        System.out.println("Dependency path: " + localPath + File.separator + JAR_FILENAME);
        return localPath + File.separator + JAR_FILENAME;
    }

    private synchronized void addDependency() {
        try {
            final String dependencyPath = getDependencyPath();
            final URL    jarUrl         = new File(dependencyPath).toURI().toURL();

            // Load the JAR using the current thread context class loader as parent
            final URLClassLoader classLoader = new URLClassLoader(new URL[]{ jarUrl }, Thread.currentThread().getContextClassLoader());

            // Load the class from the dynamically loaded JAR
            this.dynamicClass  = Class.forName(this.DYNAMIC_CLASS_NAME, true, classLoader);
            this.infoLogMethod = dynamicClass.getMethod("info", String.class);

            this.loadButton.setEnabled(false);
            this.invokeButton.setEnabled(true);
        } catch (ClassNotFoundException | NoSuchMethodException | MalformedURLException e) {
            System.err.println("An error occurred: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void callMethodFromVulnerableDependency(final String message) {
        if (null == this.dynamicClass || null == this.infoLogMethod) { return; }
        try {
            final Object instance = this.dynamicClass.newInstance();
            this.infoLogMethod.invoke(instance, message);
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            throw new RuntimeException(e);
        }
    }


    public static void main(String[] args) {
        new Main();
    }
}
