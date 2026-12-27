package com.yago.mapsrapido;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String WAZE = "com.waze";
    private static final String TOMTOM = "com.tomtom.speedcams.android.map";
    private static final String TOMTOM_GO = "com.tomtom.gplay.navapp";
    private static final String GMAPS = "com.google.android.apps.maps";

    private LinearLayout root, actions;
    private EditText input;
    private TextView status, time;
    private double[] point;
    private int request;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        new Thread(Resolver::warmUp).start();

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);

        input = new EditText(this);
        input.setHint("Pega un link de Google Maps");
        input.setMaxLines(2);
        input.setTextSize(15);
        input.setTextColor(getColor(R.color.texto));
        input.setHintTextColor(getColor(R.color.suave));
        input.setBackgroundResource(R.drawable.tarjeta);
        input.setPadding(dp(16), dp(16), dp(16), dp(16));
        root.addView(input);
        row(root, "Buscar", getDrawable(R.drawable.buscar), () -> resolve(input.getText().toString()));

        status = new TextView(this);
        status.setTextSize(22);
        status.setTypeface(Typeface.DEFAULT_BOLD);
        status.setTextColor(getColor(R.color.texto));
        status.setTextIsSelectable(true);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(28), 0, 0);
        root.addView(status);

        time = new TextView(this);
        time.setTextColor(getColor(R.color.suave));
        time.setGravity(Gravity.CENTER);
        time.setPadding(0, dp(4), 0, dp(12));
        root.addView(time);

        actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.VERTICAL);
        actions.setVisibility(View.GONE);
        root.addView(actions);
        app("Waze", WAZE, () -> open("https://waze.com/ul?navigate=yes&ll=" + coords(), WAZE));
        app("TomTom", TOMTOM, () -> openTomTom(TOMTOM));
        app("TomTom GO", TOMTOM_GO, () -> openTomTom(TOMTOM_GO));
        app("Google Maps", GMAPS, () -> open("google.navigation:q=" + coords(), GMAPS));
        row(actions, "Otra app", getDrawable(R.drawable.otra), () -> open("geo:" + coords() + "?q=" + coords(), null));
        row(actions, "Copiar coordenadas", getDrawable(R.drawable.copiar), () -> {
            copy();
            toast("Copiado");
        });
        setContentView(scroll);
        handle(getIntent());
    }

    private void handle(Intent intent) {
        String text = Intent.ACTION_SEND.equals(intent.getAction())
                ? intent.getStringExtra(Intent.EXTRA_TEXT) : intent.getDataString();
        if (text != null) {
            input.setText(text);
            resolve(text);
        }
    }

    private void resolve(String text) {
        int id = ++request;
        long start = SystemClock.elapsedRealtime();
        actions.setVisibility(View.GONE);
        status.setText("Buscando…");
        time.setText("");
        new Thread(() -> {
            double[] result = null;
            String error = "No se encontraron coordenadas";
            try {
                result = Resolver.resolve(text);
            } catch (IOException | RuntimeException e) {
                error = "Error: " + e.getMessage();
            }
            double[] c = result;
            String msg = error;
            long ms = SystemClock.elapsedRealtime() - start;
            runOnUiThread(() -> {
                if (id != request) return; // ya hay otra busqueda en marcha
                point = c;
                status.setText(c == null ? msg : coords());
                time.setText(c == null ? "" : ms + " ms");
                actions.setVisibility(c == null ? View.GONE : View.VISIBLE);
            });
        }).start();
    }

    private String coords() {
        return String.format(Locale.US, "%.7f,%.7f", point[0], point[1]);
    }

    private void open(String uri, String pkg) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(pkg);
        launch(pkg == null ? Intent.createChooser(intent, "Abrir con") : intent);
    }

    private void launch(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            toast("App no instalada");
        }
    }

    /** Las versiones de TomTom varian en lo que aceptan: probamos y, si nada va, la abrimos con las coordenadas copiadas. */
    private void openTomTom(String pkg) {
        for (String uri : new String[]{"google.navigation:q=" + coords(), "geo:" + coords() + "?q=" + coords()}) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(pkg));
                return;
            } catch (ActivityNotFoundException ignored) {
            }
        }
        copy();
        Intent app = getPackageManager().getLaunchIntentForPackage(pkg);
        if (app == null) {
            toast("No se puede abrir TomTom");
            return;
        }
        toast("Coordenadas copiadas: pégalas en el buscador de TomTom");
        startActivity(app);
    }

    private void copy() {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("coordenadas", coords()));
    }

    /** Fila con el icono real de la app; si no esta instalada, no se muestra. */
    private void app(String text, String pkg, Runnable action) {
        try {
            row(actions, text, getPackageManager().getApplicationIcon(pkg), action);
        } catch (PackageManager.NameNotFoundException ignored) {
        }
    }

    private void row(LinearLayout parent, String text, Drawable icon, Runnable action) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextSize(17);
        b.setTextColor(getColor(R.color.texto));
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setBackgroundResource(R.drawable.tarjeta);
        b.setPadding(dp(16), dp(12), dp(16), dp(12));
        icon.setBounds(0, 0, dp(36), dp(36));
        b.setCompoundDrawablesRelative(icon, null, null, null);
        b.setCompoundDrawablePadding(dp(16));
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        parent.addView(b, lp);
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
}
