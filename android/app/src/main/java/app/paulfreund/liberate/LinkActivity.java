package app.paulfreund.liberate;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class LinkActivity extends Activity {
    private final ExecutorService classifier = Executors.newSingleThreadExecutor();
    private TextView message;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        message = new TextView(this);
        message.setTextSize(20);
        layout.addView(message);
        Button close = new Button(this);
        close.setText("Schließen");
        close.setOnClickListener(view -> finish());
        layout.addView(close);
        setContentView(layout);

        Uri link = getIntent().getData();
        if (!YouTubeVideo.isYouTubeAddress(link)) {
            message.setText("Dieser YouTube-Link konnte nicht geöffnet werden.");
            return;
        }
        if (YouTubeVideo.isShortsPath(link)) {
            showBlocked();
            return;
        }
        String id = YouTubeVideo.videoId(link);
        if (id == null) {
            openYouTube(link);
            return;
        }
        message.setText("YouTube-Video wird geprüft …");
        classifier.execute(() -> {
            YouTubeVideo.Kind kind;
            try {
                kind = YouTubeVideo.classify(id);
            } catch (IOException error) {
                kind = YouTubeVideo.Kind.UNKNOWN;
            }
            YouTubeVideo.Kind result = kind;
            runOnUiThread(() -> applyResult(link, result));
        });
    }

    private void applyResult(Uri link, YouTubeVideo.Kind result) {
        if (isFinishing() || isDestroyed()) return;
        if (result == YouTubeVideo.Kind.SHORT) {
            showBlocked();
            return;
        }
        openYouTube(link);
    }

    private void openYouTube(Uri link) {
        Intent open = new Intent(Intent.ACTION_VIEW, link.buildUpon().scheme("https").build());
        open.setPackage("com.google.android.youtube");
        try {
            startActivity(open);
            finish();
        } catch (ActivityNotFoundException error) {
            message.setText("Die offizielle YouTube-App kann den Link nicht öffnen.");
        }
    }

    private void showBlocked() {
        message.setText("YouTube Short blockiert.");
    }

    @Override protected void onDestroy() {
        classifier.shutdownNow();
        super.onDestroy();
    }
}
