package fr.intervalle.stepway;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Classic Bluetooth SPP only; paired devices, no discovery and no internet. */
// Caller checks BLUETOOTH_CONNECT; platform revocation also fails closed.
@android.annotation.SuppressLint("MissingPermission")
final class BluetoothElmPort implements Elm.Port, Closeable {
    private static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private final BluetoothSocket socket;
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private final AtomicBoolean closed = new AtomicBoolean();
    private InputStream in;
    private OutputStream out;

    BluetoothElmPort(BluetoothDevice device) throws IOException {
        socket = device.createRfcommSocketToServiceRecord(SPP);
    }

    void connect() throws IOException {
        ScheduledFuture<?> deadline = arm(15);
        try {
            socket.connect();
            in = socket.getInputStream();
            out = socket.getOutputStream();
            if (closed.get()) throw Elm.fail("Connexion Bluetooth interrompue.");
        } catch (IOException | RuntimeException e) {
            close();
            throw e;
        } finally { deadline.cancel(false); }
    }

    private ScheduledFuture<?> arm(int seconds) throws IOException {
        if (closed.get()) throw Elm.fail("Liaison fermée.");
        try { return timer.schedule(this::close, seconds, TimeUnit.SECONDS); }
        catch (java.util.concurrent.RejectedExecutionException e) { throw Elm.fail("Liaison fermée."); }
    }

    @Override public synchronized String exchange(String command) throws IOException {
        ReadOnlyPolicy.requireAllowed(command);
        if (in == null || out == null || closed.get()) throw Elm.fail("Boîtier non connecté.");
        ScheduledFuture<?> deadline = arm(6);
        try {
            out.write((command + "\r").getBytes(StandardCharsets.US_ASCII));
            out.flush();
            ByteArrayOutputStream response = new ByteArrayOutputStream();
            while (true) {
                int b = in.read();
                if (b < 0 || closed.get()) throw Elm.fail("Liaison Bluetooth interrompue.");
                if (b == '>') return new String(response.toByteArray(), StandardCharsets.US_ASCII);
                if (response.size() >= 2048 || b > 127) throw Elm.fail("Réponse ELM invalide.");
                response.write(b);
            }
        } catch (IOException | RuntimeException e) {
            close();
            throw e;
        } finally { deadline.cancel(false); }
    }

    @Override public void close() {
        if (closed.compareAndSet(false,true)) {
            try { socket.close(); } catch (IOException ignored) { }
            timer.shutdownNow();
        }
    }
}
