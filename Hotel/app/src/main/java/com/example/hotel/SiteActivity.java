package com.example.hotel;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.provider.CalendarContract;
import android.util.Base64;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Қонақтарға арналған сайт (web/site.html) және веб-панель (web/index.html) қосымша ішінде.
 * Файлдар APK-дағы assets/web ішінде, WebView оларды https://appassets.androidplatform.net/web/
 * мекенжайы арқылы ашады: localStorage, SHA-256 (crypto.subtle) және SQLite WASM жұмыс істейді.
 * Сайттың басып шығару және күнтізбеге қосу батырмалары Android-тың өз құралдарына беріледі.
 * Сайт базасы әр өзгерісте databases/site.db файлына жазылады: Android Studio-ның Database Inspector
 * құралы оны hotel.db (Pro қосымшасы) жанынан көрсетеді.
 */
public class SiteActivity extends AppCompatActivity {

    private static final String TAG = "HOTEL_SITE";
    static final String HOST = "appassets.androidplatform.net";
    static final String BASE = "https://" + HOST + "/web/";
    static final String EXTRA_PAGE = "page";

    private static final Map<String, String> MIME = new HashMap<>();
    static {
        MIME.put("html", "text/html");
        MIME.put("js", "text/javascript");
        MIME.put("css", "text/css");
        MIME.put("webp", "image/webp");
        MIME.put("jpg", "image/jpeg");
        MIME.put("png", "image/png");
        MIME.put("mp4", "video/mp4");
    }

    /** Ашық терезе, күнтізбе, галерея немесе мәзір болса, Escape арқылы жабады; әйтпесе 0 қайтарады */
    private static final String JS_CLOSE = "(function(){var o=document.getElementById('ov'),l=document.getElementById('lb'),"
            + "d=document.getElementById('drawer'),p=(typeof POP!=='undefined'&&POP);"
            + "if((o&&!o.hidden)||(l&&!l.hidden)||(d&&!d.hidden)||p){dispatchEvent(new KeyboardEvent('keydown',{key:'Escape'}));return 1}return 0})()";

    private WebView web;
    private DbHelper pro;                 // hotel.db: Pro қосымшасының базасы
    private SQLiteDatabase siteDb;        // site.db: сайт базасының көшірмесі (қосымша арқылы жазылады)
    private final Object dbLock = new Object();

    /** Сайттан шақырылатын әдістер: window.AndroidApp */
    public class Bridge {
        @JavascriptInterface
        public void print() {
            runOnUiThread(() -> {
                PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                if (pm == null) return;
                pm.print("Qonaquy_shot", web.createPrintDocumentAdapter("Qonaquy_shot"),
                        new PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build());
                Log.d(TAG, "Шот-түбіртек басып шығаруға жіберілді");
            });
        }

        /** Брондауды телефонның күнтізбесіне қосу (сайттағы .ics файлының баламасы) */
        @JavascriptInterface
        public void addToCalendar(String title, String checkin, String checkout, String location) {
            runOnUiThread(() -> {
                SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                f.setTimeZone(TimeZone.getTimeZone("UTC"));
                try {
                    Date ci = f.parse(checkin), co = f.parse(checkout);
                    Intent i = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                            .putExtra(CalendarContract.Events.TITLE, title)
                            .putExtra(CalendarContract.Events.EVENT_LOCATION, location)
                            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
                            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, ci.getTime())
                            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, co.getTime());
                    startActivity(i);
                } catch (ParseException | NullPointerException e) {
                    Log.w(TAG, "Күн қате: " + checkin + " / " + checkout, e);
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(SiteActivity.this, R.string.site_no_calendar, Toast.LENGTH_SHORT).show();
                }
            });
        }

        /** core.js save(): sql.js базасы (base64) → databases/site.db */
        @JavascriptInterface
        public void saveDb(String b64) {
            writeSiteDb(b64);
        }
    }

    /**
     * Сайттан келген базаны (sql.js экспорты) уақытша файлға жазып, ATTACH арқылы site.db ішіне
     * бір транзакциямен көшіреді. Жазу қосымшаның ашық байланысы арқылы өтеді, сондықтан
     * Database Inspector-дағы Live updates жаңа брондауларды өзі көрсетеді.
     */
    private void writeSiteDb(String b64) {
        byte[] bytes;
        try {
            bytes = Base64.decode(b64, Base64.DEFAULT);
        } catch (IllegalArgumentException e) {
            Log.w(TAG, "site.db: base64 қате", e);
            return;
        }
        File f = getDatabasePath("site.db");
        File dir = f.getParentFile();
        if (dir != null && !dir.exists() && !dir.mkdirs()) Log.w(TAG, "databases бумасы жасалмады");
        File in = new File(getCacheDir(), "site_in.db");
        synchronized (dbLock) {
            if (isDestroyed()) return;
            try (FileOutputStream out = new FileOutputStream(in)) {
                out.write(bytes);
            } catch (IOException e) {
                Log.w(TAG, "site.db жазылмады", e);
                return;
            }
            try {
                if (siteDb == null) {
                    siteDb = SQLiteDatabase.openOrCreateDatabase(f, null);
                    siteDb.disableWriteAheadLogging();
                }
                syncFrom(in);
                Log.d(TAG, "site.db жаңартылды: " + bytes.length + " байт");
            } catch (RuntimeException e) {
                Log.w(TAG, "site.db жаңартылмады", e);
            } finally {
                if (!in.delete()) Log.w(TAG, "site_in.db өшірілмеді");
            }
        }
    }

    /** src базасындағы кестелерді site.db ішіне көшіру; құрылымы өзгерген кесте қайта жасалады */
    private void syncFrom(File src) {
        SQLiteDatabase d = siteDb;
        d.execSQL("ATTACH DATABASE ? AS src", new Object[]{src.getPath()});
        try {
            Map<String, String> want = schema(d, "src", "table"), have = schema(d, "main", "table");
            d.beginTransaction();
            try {
                for (String t : have.keySet())
                    if (!want.containsKey(t)) d.execSQL("DROP TABLE main.\"" + t + "\"");
                for (Map.Entry<String, String> e : want.entrySet()) {
                    String t = e.getKey(), q = "\"" + t + "\"";
                    if (!e.getValue().equals(have.get(t))) {
                        if (have.containsKey(t)) d.execSQL("DROP TABLE main." + q);
                        d.execSQL(e.getValue());
                    }
                    d.execSQL("DELETE FROM main." + q);
                    d.execSQL("INSERT INTO main." + q + " SELECT * FROM src." + q);
                }
                if (exists(d, "src", "sqlite_sequence") && exists(d, "main", "sqlite_sequence")) {
                    d.execSQL("DELETE FROM main.sqlite_sequence");
                    d.execSQL("INSERT INTO main.sqlite_sequence SELECT * FROM src.sqlite_sequence");
                }
                Map<String, String> haveIdx = schema(d, "main", "index");
                for (Map.Entry<String, String> e : schema(d, "src", "index").entrySet())
                    if (!haveIdx.containsKey(e.getKey())) d.execSQL(e.getValue());
                d.setTransactionSuccessful();
            } finally {
                d.endTransaction();
            }
        } finally {
            d.execSQL("DETACH DATABASE src");
        }
    }

    /** Кесте не индекс аты → CREATE мәтіні (sqlite_ жүйелік нысандарынсыз) */
    private static Map<String, String> schema(SQLiteDatabase d, String db, String type) {
        Map<String, String> m = new java.util.LinkedHashMap<>();
        try (android.database.Cursor c = d.rawQuery("SELECT name, sql FROM " + db + ".sqlite_master WHERE type = ? "
                + "AND sql IS NOT NULL AND name NOT LIKE 'sqlite_%' ORDER BY rowid", new String[]{type})) {
            while (c.moveToNext()) m.put(c.getString(0), c.getString(1));
        }
        return m;
    }

    private static boolean exists(SQLiteDatabase d, String db, String name) {
        try (android.database.Cursor c = d.rawQuery("SELECT 1 FROM " + db + ".sqlite_master WHERE name = ?", new String[]{name})) {
            return c.moveToFirst();
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (0 != (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE)) WebView.setWebContentsDebuggingEnabled(true);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF12100D);
        web = new WebView(this);
        web.setBackgroundColor(0xFF12100D);
        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        // Pro базасын да ашық ұстау: Database Inspector екі базаны да көрсетеді
        pro = new DbHelper(this);
        pro.getReadableDatabase();

        // Экран жиегіне дейін: жүйелік жолақтар мен пернетақтаға орын қалдыру
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Bridge(), "AndroidApp");
        web.setWebViewClient(new Client());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                web.evaluateJavascript(JS_CLOSE, closed -> {
                    if ("1".equals(closed)) return;
                    if (web.canGoBack()) web.goBack();
                    else finish();
                });
            }
        });

        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else {
            String page = getIntent().getStringExtra(EXTRA_PAGE);
            web.loadUrl(BASE + (page != null ? page : "site.html"));
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        synchronized (dbLock) {
            if (siteDb != null) { siteDb.close(); siteDb = null; }
        }
        pro.close();
        super.onDestroy();
    }

    private class Client extends WebViewClient {
        /** assets/web ішіндегі файлдарды https мекенжайы арқылы беру */
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
            Uri u = req.getUrl();
            if (!HOST.equals(u.getHost()) || u.getPath() == null || !u.getPath().startsWith("/web/")) return null;
            String name = u.getPath().substring(1);
            String ext = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
            String mime = MIME.containsKey(ext) ? MIME.get(ext) : "application/octet-stream";
            try {
                InputStream in = getAssets().open(name);
                return new WebResourceResponse(mime, "UTF-8", in);
            } catch (IOException e) {
                WebResourceResponse r = new WebResourceResponse("text/plain", "UTF-8", null);
                r.setStatusCodeAndReasonPhrase(404, "Not Found");
                return r;
            }
        }

        /** Телефон, WhatsApp, пошта, карта және басқа сайттар — телефонның өз қосымшаларында */
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
            Uri u = req.getUrl();
            if (HOST.equals(u.getHost())) return false;
            String sc = u.getScheme();
            if (!req.isForMainFrame() && ("http".equals(sc) || "https".equals(sc))) return false;
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, u));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(SiteActivity.this, u.toString(), Toast.LENGTH_SHORT).show();
            }
            return true;
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            Log.d(TAG, "Бет ашылды: " + url);
            // window.print() → Android басып шығару; SQLite кітапханасы жүктелмесе, интернет жоқ
            view.evaluateJavascript("window.print=function(){AndroidApp.print()};typeof initSqlJs", type -> {
                if ("\"undefined\"".equals(type)) showOffline();
            });
        }
    }

    private void showOffline() {
        if (isFinishing()) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.site_offline_t)
                .setMessage(R.string.site_offline_m)
                .setPositiveButton(R.string.site_retry, (d, w) -> web.reload())
                .setNegativeButton(R.string.site_pro, (d, w) -> startActivity(new Intent(this, LoginActivity.class)))
                .show();
    }
}
