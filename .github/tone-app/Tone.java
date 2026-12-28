package io.github.sirionero.tone;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;

/**
 * Opened from adb: starts the player, a foreground service, so the tone goes on behind other apps. With
 * --es message <text> (and --es title <title>) it posts a message instead, as an app's own notification
 * that alerts: one Android shows in full, not folded away with the silent ones.
 */
public class Tone extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String message = getIntent().getStringExtra("message");
        if (message != null) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            NotificationChannel channel = new NotificationChannel("message", "Messages", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setSound(null, null);
            manager.createNotificationChannel(channel);
            String title = getIntent().getStringExtra("title");
            manager.notify(2, new Notification.Builder(this, "message")
                    .setContentTitle(title != null ? title : "Message")
                    .setContentText(message)
                    .setSmallIcon(android.R.drawable.sym_action_chat)
                    .build());
        } else {
            startForegroundService(new Intent(this, Player.class));
        }
        finish();
    }

    /** A 440 Hz tone as media, for 15 minutes or until stopped (am stopservice). */
    public static class Player extends Service implements Runnable {
        private volatile boolean on = true;
        private Thread thread;

        @Override
        public IBinder onBind(Intent intent) {
            return null;
        }

        @Override
        public int onStartCommand(Intent intent, int flags, int startId) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel("tone", "Tone", NotificationManager.IMPORTANCE_LOW));
            Notification notification = new Notification.Builder(this, "tone")
                    .setContentTitle("Tone")
                    .setContentText("A tone for myCar's capture")
                    .setSmallIcon(android.R.drawable.ic_media_play)
                    .build();
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            if (thread == null) {
                thread = new Thread(this, "tone");
                thread.start();
            }
            return START_NOT_STICKY;
        }

        @Override
        public void run() {
            int rate = 48000;
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(rate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            short[] buffer = new short[rate / 10];
            double phase = 0;
            track.play();
            Log.i("Tone", "playing");
            long end = System.currentTimeMillis() + 15 * 60 * 1000L;
            while (on && System.currentTimeMillis() < end) {
                for (int i = 0; i < buffer.length; i++) {
                    buffer[i] = (short) (Math.sin(phase) * 8000);
                    phase += 2 * Math.PI * 440 / rate;
                    if (phase > 2 * Math.PI) phase -= 2 * Math.PI;
                }
                track.write(buffer, 0, buffer.length);
            }
            track.stop();
            track.release();
            Log.i("Tone", "stopped");
        }

        @Override
        public void onDestroy() {
            on = false;
        }
    }
}
