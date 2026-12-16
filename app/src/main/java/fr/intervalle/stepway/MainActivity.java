package fr.intervalle.stepway;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.WindowInsets;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Runtime permission is checked before enumerating or connecting; revocation is handled as an error.
@android.annotation.SuppressLint("MissingPermission")
public final class MainActivity extends Activity {
    private static final int BG=0xff0a1623, PANEL=0xff13283a, FG=0xffeef6f8,
        MUTED=0xffa4bdc9, ACCENT=0xff65e0cd, AMBER=0xffffd18a;
    private static final int CONNECT_PERMISSION=41;
    private final List<BluetoothDevice> devices=new ArrayList<>();
    private Spinner selector;
    private Button refresh, read, cancel;
    private TextView status, km, days, details;
    private Session active;

    private static final class Session {
        private boolean cancelled;
        private BluetoothElmPort port;
        synchronized boolean attach(BluetoothElmPort p) {
            if (cancelled) { p.close(); return false; }
            port=p; return true;
        }
        synchronized void cancel() {
            cancelled=true;
            if (port!=null) port.close();
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20),dp(24),dp(20),dp(24));
        scroll.addView(root);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            if (Build.VERSION.SDK_INT>=30) {
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                root.setPadding(dp(20)+bars.left,dp(24)+bars.top,dp(20)+bars.right,dp(24)+bars.bottom);
            } else {
                root.setPadding(dp(20),dp(24),dp(20),dp(24));
            }
            return insets;
        });
        setContentView(scroll);
        root.addView(label("STELLAR / OBD",14,ACCENT,true));
        root.addView(label("Entretien",34,FG,true));
        root.addView(label("Dacia Sandero II Stepway • X52",16,MUTED,false));

        LinearLayout connection=panel(root);
        connection.addView(label("Adaptateur Bluetooth",18,FG,true));
        connection.addView(label("Appairez le Vgate dans les paramètres Android, puis sélectionnez-le ici.",14,MUTED,false));
        selector=new Spinner(this);
        connection.addView(selector,new LinearLayout.LayoutParams(-1,dp(54)));
        refresh=button("Actualiser les appareils",false);
        connection.addView(refresh); refresh.setOnClickListener(v->loadDevices(true));
        read=button("Lire les échéances",true);
        connection.addView(read); read.setOnClickListener(v->begin());
        cancel=button("Annuler la lecture",false);
        connection.addView(cancel); cancel.setOnClickListener(v->stop("Lecture annulée."));
        cancel.setEnabled(false);
        status=label("Sélectionnez un appareil appairé.",15,MUTED,false);
        connection.addView(status);

        LinearLayout result=panel(root);
        result.addView(label("Prochaine vidange",18,FG,true));
        LinearLayout metrics=new LinearLayout(this);
        metrics.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout left=new LinearLayout(this), right=new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL); right.setOrientation(LinearLayout.VERTICAL);
        metrics.addView(left,new LinearLayout.LayoutParams(0,-2,1));
        metrics.addView(right,new LinearLayout.LayoutParams(0,-2,1));
        km=label("—",32,ACCENT,true); days=label("—",32,ACCENT,true);
        left.addView(km); left.addView(label("Kilomètres restants",13,MUTED,false));
        right.addView(days); right.addView(label("Jours restants",13,MUTED,false));
        result.addView(metrics);
        details=label("Aucune lecture effectuée.",15,MUTED,false);
        result.addView(details);

        LinearLayout safety=panel(root);
        safety.addView(label("Remise à zéro",18,FG,true));
        safety.addView(label("Verrouillée dans cette version",15,AMBER,true));
        safety.addView(label("La commande d’écriture n’est pas validée sur véhicule. Aucune remise à zéro ni modification des intervalles n’est possible.",14,MUTED,false));
        Button reset=button("Remise à zéro indisponible",false);
        reset.setEnabled(false); safety.addView(reset);
        root.addView(label("v0.1.0 • Prototype non validé sur véhicule. À utiliser à l’arrêt, moteur coupé, contact mis. Vérifiez les valeurs sur le tableau de bord.",13,MUTED,false));
        loadDevices(false);
    }

    private int dp(int value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private TextView label(String value,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setPadding(0,dp(4),0,dp(5));
        if (bold) t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    private LinearLayout panel(LinearLayout root) {
        LinearLayout p=new LinearLayout(this); p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(16),dp(14),dp(16),dp(16));
        GradientDrawable bg=new GradientDrawable(); bg.setColor(PANEL); bg.setCornerRadius(dp(18)); p.setBackground(bg);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.topMargin=dp(18); lp.bottomMargin=dp(6);
        root.addView(p,lp); return p;
    }
    private Button button(String text,boolean primary) {
        Button b=new Button(this); b.setText(text); b.setAllCaps(false);
        b.setTextColor(primary?BG:FG);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(primary?ACCENT:0xff284357));
        return b;
    }
    private boolean permitted() {
        return Build.VERSION.SDK_INT<31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;
    }
    private BluetoothAdapter adapter() {
        BluetoothManager manager=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);
        return manager==null?null:manager.getAdapter();
    }
    private void loadDevices(boolean request) {
        if (active!=null) return;
        devices.clear();
        List<String> names=new ArrayList<>();
        String message;
        try {
            BluetoothAdapter adapter=adapter();
            if (adapter==null) message="Bluetooth non disponible sur ce téléphone.";
            else if (!permitted()) {
                message="Autorisez l’accès aux appareils Bluetooth.";
                if (request) requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},CONNECT_PERMISSION);
            } else if (!adapter.isEnabled()) message="Activez le Bluetooth dans les paramètres Android.";
            else {
                devices.addAll(adapter.getBondedDevices());
                Collections.sort(devices,(a,b)->a.getAddress().compareTo(b.getAddress()));
                for (BluetoothDevice d:devices) names.add((d.getName()==null?"Appareil Bluetooth":d.getName())+" · "+d.getAddress());
                message=devices.isEmpty()?"Aucun appareil appairé. Appairez le Vgate.":"Sélectionnez votre Vgate ELM327 (Bluetooth classique).";
            }
        } catch (RuntimeException e) { devices.clear(); names.clear(); message="Impossible de lister les appareils Bluetooth."; }
        if (names.isEmpty()) names.add("Aucun appareil disponible");
        ArrayAdapter<String> rows=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,names);
        rows.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        selector.setAdapter(rows); selector.setEnabled(!devices.isEmpty());
        read.setEnabled(!devices.isEmpty()); refresh.setEnabled(true);
        status.setText(message);
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==CONNECT_PERMISSION) loadDevices(false);
    }
    private void begin() {
        if (active!=null || !permitted()) { if (!permitted()) loadDevices(true); return; }
        int index=selector.getSelectedItemPosition();
        if (index<0 || index>=devices.size()) return;
        BluetoothDevice selected=devices.get(index);
        new android.app.AlertDialog.Builder(this).setTitle("Lecture à l’arrêt")
            .setMessage("Confirmez que le véhicule est stationné, moteur coupé et contact mis. La remise à zéro reste verrouillée.")
            .setNegativeButton("Annuler",null)
            .setPositiveButton("Lire",(d,w)->start(selected)).show();
    }
    private void clearReading() {
        km.setText("—"); days.setText("—"); details.setText("Aucune lecture valide.");
    }
    private void start(BluetoothDevice selected) {
        if (active!=null) return;
        clearReading(); Session current=new Session(); active=current;
        selector.setEnabled(false); refresh.setEnabled(false); read.setEnabled(false); cancel.setEnabled(true);
        status.setText("Connexion au boîtier…");
        new Thread(()->{
            try (BluetoothElmPort port=new BluetoothElmPort(selected)) {
                if (!current.attach(port)) return;
                port.connect();
                X52 vehicle=new X52(port,s->runOnUiThread(()->{
                    if(active==current) status.setText(s);
                }),SystemClock::elapsedRealtime);
                X52.Reading reading=vehicle.read();
                runOnUiThread(()->{
                    if(active!=current) return;
                    km.setText(String.valueOf(reading.km)); days.setText(String.valueOf(reading.days));
                    details.setText("Intervalle configuré : "+reading.maxKm+" km / "+reading.maxDays+
                        " jours\nCompteur : "+reading.version()+" · "+reading.voltage());
                    finishSession(current,"Lecture terminée. Valeurs à comparer au tableau de bord.");
                });
            } catch (Exception e) {
                runOnUiThread(()->{
                    if(active!=current) return;
                    clearReading();
                    finishSession(current,"Lecture impossible : "+(e.getMessage()==null?"erreur Bluetooth ou diagnostic":e.getMessage()));
                });
            }
        },"stellar-read").start();
    }
    private void finishSession(Session current,String message) {
        if (active!=current) return;
        active=null; current.cancel(); cancel.setEnabled(false);
        selector.setEnabled(!devices.isEmpty()); read.setEnabled(!devices.isEmpty()); refresh.setEnabled(true);
        status.setText(message);
    }
    private void stop(String message) {
        if(active!=null) { clearReading(); finishSession(active,message); }
    }
    @Override protected void onStop() { stop("Lecture interrompue : application en arrière-plan."); super.onStop(); }
    @Override protected void onDestroy() { stop("Lecture interrompue."); super.onDestroy(); }
}
