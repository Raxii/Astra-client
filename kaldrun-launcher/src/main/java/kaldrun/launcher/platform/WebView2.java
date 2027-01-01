package kaldrun.launcher.platform;

import com.sun.jna.Callback;
import com.sun.jna.CallbackReference;
import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.Guid.GUID;
import com.sun.jna.platform.win32.Ole32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary.StdCallCallback;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Navegador de Windows (Edge WebView2) dentro de una ventana nuestra, siempre en modo privado. JavaFX sólo ofrece el suyo, mucho
 * más pesado. Habla directamente con las interfaces COM: los números son la posición de cada función en {@code WebView2.h} 1.0.4443,
 * que Microsoft no cambia nunca. Todo ocurre en el hilo de interfaz. Sólo Windows x64.
 */
public final class WebView2 implements AutoCloseable {

    private static final int QUERY_INTERFACE = 0;
    private static final int RELEASE = 2;
    private static final int ENVIRONMENT_CREATE_OPTIONS = 20;
    private static final int ENVIRONMENT_CREATE_CONTROLLER = 21;
    private static final int OPTIONS_PUT_PRIVATE = 6;
    private static final int CONTROLLER_PUT_BOUNDS = 6;
    private static final int CONTROLLER_MOVE_FOCUS = 12;
    private static final int CONTROLLER_CLOSE = 24;
    private static final int CONTROLLER_GET_VIEW = 25;
    private static final int VIEW_NAVIGATE = 5;
    private static final int VIEW_ADD_NAVIGATION_STARTING = 7;
    private static final int NAVIGATION_GET_URI = 3;
    private static final int NAVIGATION_PUT_CANCEL = 8;

    private static final String ENVIRONMENT_10 = "{ee0eb9df-6f12-46ce-b53f-3f47b9c928e0}";
    private static final String ENVIRONMENT_HANDLER = "{4e8a3389-c9d8-4bd2-b6b5-124fee6cc14d}";
    private static final String CONTROLLER_HANDLER = "{6c4819f3-c9b7-4260-8127-c9f5bde7f68c}";
    private static final String NAVIGATION_HANDLER = "{9adbe429-f36d-432b-9ddc-f8881fbd76e3}";

    private static NativeLibrary loader;

    private final HWND parent;
    private final String page;
    private final Predicate<String> navigating;
    private final Consumer<IOException> failed;
    private Pointer controller;
    private boolean closed;

    /**
     * Empieza a abrir {@code page}; termina más tarde, en el mismo hilo.
     *
     * @param folder     archivos del navegador; por el modo privado no incluyen cookies ni historial
     * @param navigating recibe cada dirección antes de cargarla; devuelve falso para detenerla
     * @param failed     avisa si este equipo no tiene WebView2 o no se puede usar
     */
    public WebView2(HWND parent, Path folder, String page, Predicate<String> navigating, Consumer<IOException> failed) {
        this.parent = parent;
        this.page = page;
        this.navigating = navigating;
        this.failed = failed;
        attempt(() -> {
            Files.createDirectories(folder);
            pass(new Handler(ENVIRONMENT_HANDLER, (code, environment) -> attempt(() -> createController(code, environment))),
                    handler -> loader(folder).getFunction("CreateCoreWebView2EnvironmentWithOptions")
                            .invokeInt(new Object[] {null, new WString(folder.toString()), null, handler}));
        });
    }

    private void createController(int code, Pointer environment) throws IOException {
        check(code);
        if (closed) {
            return;
        }
        Pointer environment10 = query(environment, ENVIRONMENT_10); // falta en versiones de 2022 o anteriores
        try {
            Pointer options = get(environment10, ENVIRONMENT_CREATE_OPTIONS);
            try {
                check(call(options, OPTIONS_PUT_PRIVATE, 1));
                pass(new Handler(CONTROLLER_HANDLER, (result, created) -> attempt(() -> show(result, created))),
                        handler -> call(environment10, ENVIRONMENT_CREATE_CONTROLLER, parent, options, handler));
            } finally {
                call(options, RELEASE);
            }
        } finally {
            call(environment10, RELEASE);
        }
    }

    private void show(int code, Pointer created) throws IOException {
        check(code);
        call(created, 1); // AddRef: lo conservamos hasta cerrar
        controller = created;
        if (closed) {
            release();
            return;
        }
        fit();
        Pointer view = get(controller, CONTROLLER_GET_VIEW);
        try {
            // Esta llamada devuelve (emisor, datos): los datos llegan como segundo parámetro, igual que en las otras dos.
            pass(new Handler(NAVIGATION_HANDLER, (sender, event) -> attempt(() -> starting(event))),
                    handler -> call(view, VIEW_ADD_NAVIGATION_STARTING, handler, new Memory(Long.BYTES)));
            check(call(view, VIEW_NAVIGATE, new WString(page)));
            call(controller, CONTROLLER_MOVE_FOCUS, 0);
        } finally {
            call(view, RELEASE);
        }
    }

    private void starting(Pointer event) throws IOException {
        Pointer text = get(event, NAVIGATION_GET_URI);
        String address = text.getWideString(0);
        Ole32.INSTANCE.CoTaskMemFree(text);
        if (closed || !navigating.test(address)) {
            check(call(event, NAVIGATION_PUT_CANCEL, 1));
        }
    }

    /** Ocupa toda la ventana. Hay que repetirlo si cambia de tamaño o de escala. */
    public void fit() {
        if (controller != null) {
            RECT area = new RECT();
            User32.INSTANCE.GetClientRect(parent, area);
            area.write();
            call(controller, CONTROLLER_PUT_BOUNDS, area.getPointer()); // en x64, una estructura de 16 bytes se pasa por dirección
        }
    }

    @Override
    public void close() {
        closed = true;
        release();
    }

    private void release() {
        if (controller != null) {
            Pointer open = controller;
            controller = null;
            call(open, CONTROLLER_CLOSE);
            call(open, RELEASE);
        }
    }

    private interface Step {
        void run() throws IOException;
    }

    /** Una excepción no puede salir de una llamada de Windows: se entrega a {@code failed}. */
    private void attempt(Step step) {
        try {
            step.run();
        } catch (IOException e) {
            failed.accept(e);
        } catch (RuntimeException | UnsatisfiedLinkError e) {
            failed.accept(new IOException("WebView2 no se puede usar", e));
        }
    }

    /** Se extrae a nuestra carpeta y se carga por su ruta completa: nunca se busca una DLL con ese nombre en el sistema. */
    private static synchronized NativeLibrary loader(Path folder) throws IOException {
        if (loader == null) {
            Path file = folder.resolve("WebView2Loader.dll");
            try (var in = WebView2.class.getResourceAsStream("WebView2Loader.dll")) {
                if (in == null) {
                    throw new IOException("Falta WebView2Loader.dll en el JAR del launcher");
                }
                Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            }
            loader = NativeLibrary.getInstance(file.toString());
        }
        return loader;
    }

    private interface Call {
        int with(Pointer handler) throws IOException;
    }

    /** Entrega un objeto nuestro; desde ahí lo mantiene vivo quien lo recibe. */
    private static void pass(Handler handler, Call call) throws IOException {
        try {
            check(call.with(handler.object));
        } finally {
            handler.release();
        }
    }

    private static int call(Pointer object, int index, Object... arguments) {
        Object[] all = new Object[arguments.length + 1];
        all[0] = object;
        System.arraycopy(arguments, 0, all, 1, arguments.length);
        return Function.getFunction(object.getPointer(0).getPointer((long) index * Native.POINTER_SIZE)).invokeInt(all);
    }

    private static Pointer get(Pointer object, int index) throws IOException {
        PointerByReference value = new PointerByReference();
        check(call(object, index, value));
        return value.getValue();
    }

    private static Pointer query(Pointer object, String id) throws IOException {
        PointerByReference value = new PointerByReference();
        check(call(object, QUERY_INTERFACE, new GUID.ByReference(GUID.fromString(id)), value));
        return value.getValue();
    }

    private static void check(int code) throws IOException {
        if (code < 0) {
            throw new IOException("WebView2 no está disponible (código 0x" + Integer.toHexString(code) + ")");
        }
    }

    /** Objeto COM mínimo con una sola función, {@code Invoke}. */
    private static final class Handler {

        interface Query extends StdCallCallback {
            int invoke(Pointer self, Pointer id, Pointer result);
        }

        interface Count extends StdCallCallback {
            int invoke(Pointer self);
        }

        interface EnvironmentOrController extends StdCallCallback {
            int invoke(Pointer self, int code, Pointer value);
        }

        interface Event extends StdCallCallback {
            int invoke(Pointer self, Pointer sender, Pointer value);
        }

        private static final int E_NOINTERFACE = 0x80004002;
        private static final GUID UNKNOWN = GUID.fromString("{00000000-0000-0000-C000-000000000046}");
        /** Evita que Java los recoja mientras Windows los tenga. */
        private static final Set<Handler> ALIVE = ConcurrentHashMap.newKeySet();

        final Memory object = new Memory(Native.POINTER_SIZE);
        private final Memory table = new Memory(4L * Native.POINTER_SIZE);
        private final Callback[] functions;
        private int references = 1;

        Handler(String id, BiConsumer<Integer, Pointer> action) {
            GUID own = GUID.fromString(id);
            Query query = (self, asked, result) -> {
                GUID wanted = new GUID(asked);
                boolean known = wanted.equals(UNKNOWN) || wanted.equals(own);
                result.setPointer(0, known ? self : null);
                if (known) {
                    retain();
                }
                return known ? 0 : E_NOINTERFACE;
            };
            Count add = self -> retain();
            Count remove = self -> release();
            Callback invoke = id.equals(NAVIGATION_HANDLER)
                    ? (Event) (self, sender, value) -> {
                        action.accept(0, value);
                        return 0;
                    }
                    : (EnvironmentOrController) (self, code, value) -> {
                        action.accept(code, value);
                        return 0;
                    };
            functions = new Callback[] {query, add, remove, invoke};
            for (int i = 0; i < functions.length; i++) {
                table.setPointer((long) i * Native.POINTER_SIZE, CallbackReference.getFunctionPointer(functions[i]));
            }
            object.setPointer(0, table);
            ALIVE.add(this);
        }

        synchronized int retain() {
            return ++references;
        }

        synchronized int release() {
            if (--references == 0) {
                ALIVE.remove(this);
            }
            return references;
        }
    }
}
