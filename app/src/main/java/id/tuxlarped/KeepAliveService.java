package id.tuxlarped;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

/**
 * Foreground-сервис: пока идёт игра, система не должна считать приложение «фоновым» и убивать
 * Box64/Wine. Сам он ничего не делает, только держит процесс приоритетным.
 */
public class KeepAliveService extends Service {
    private static final String CHANNEL = "tux_game";

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null)
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "TUXlarped", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, CHANNEL)
            .setContentTitle("TUXlarped")
            .setContentText("Hatred is running")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .build();
        startForeground(1, n);
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
