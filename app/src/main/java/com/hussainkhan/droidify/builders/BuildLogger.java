package com.hussainkhan.droidify.builders;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class BuildLogger {
    private final StringBuilder buffer = new StringBuilder();
    private final SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);

    public interface Listener {
        void onLogLine(String line);
    }

    private Listener listener;

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public synchronized void info(String msg) {
        append("INFO", msg);
    }

    public synchronized void warn(String msg) {
        append("WARN", msg);
    }

    public synchronized void error(String msg) {
        append("ERROR", msg);
    }

    private void append(String level, String msg) {
        String safe = msg == null ? "" : msg;
        String line = "[" + fmt.format(new Date()) + "] [" + level + "] " + safe;
        buffer.append(line).append('\n');
        if (listener != null) {
            listener.onLogLine(line);
        }
    }

    public synchronized String getFullLog() {
        return buffer.toString();
    }
}
