package potpourri;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Map;

// Standalone lab entry point. The production protocol does not expose GC controls.
public final class MeasuredWindowPool {
    private static ClassLoader loader(WindowPool pool, long key) throws ReflectiveOperationException {
        var windows = WindowPool.class.getDeclaredField("windows");
        windows.setAccessible(true);
        var entry = ((Map<?, ?>) windows.get(pool)).get(key);
        var loader = entry.getClass().getDeclaredField("loader");
        loader.setAccessible(true);
        return (ClassLoader) loader.get(entry);
    }

    public static void main(String[] args) throws Exception {
        var input = new DataInputStream(System.in);
        var output = new DataOutputStream(System.out);
        System.setOut(System.err);
        var seen = new ArrayList<WeakReference<ClassLoader>>();
        try (var pool = new WindowPool()) {
            for (;;) {
                long key;
                try {
                    key = input.readLong();
                } catch (EOFException closed) {
                    return;
                }
                int event = input.readInt();
                if (event == -7) {
                    // Drain Swing events before measuring closed window loaders.
                    javax.swing.SwingUtilities.invokeAndWait(() -> {});
                    System.gc();
                    int retained = 0;
                    int lastRetained = 0;
                    for (int index = 0; index < seen.size(); index++) {
                        if (seen.get(index).get() != null) {
                            retained++;
                            lastRetained = index + 1;
                        }
                    }
                    output.writeInt(retained);
                    output.writeInt(lastRetained);
                } else {
                    byte[] frame = pool.handle(input, key, event);
                    if (event == -1) seen.add(new WeakReference<>(loader(pool, key)));
                    output.writeInt(frame.length);
                    output.write(frame);
                }
                output.flush();
            }
        }
    }
}
