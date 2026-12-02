package com.example.hotel;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

/**
 * Қонақүй туралы және Google карта: қонақүйдің орны кірістірілген Google картада
 * (API кілтінсіз, embed режимі), маршрут құру, Google Maps қосымшасында ашу,
 * жақын маңдағы орындар (әуежай, мейрамхана, дәріхана...) және байланыс.
 * Координаттар баптаулардан алынады.
 */
public class HotelMapActivity extends AppCompatActivity {

    private static final String[][] NEARBY = {
            {"Әуежай", "airport"},
            {"Мейрамханалар", "restaurants"},
            {"Кофейнялар", "cafe"},
            {"Дәріхана", "pharmacy"},
            {"Банкомат", "atm"},
            {"Сауда орталығы", "shopping mall"},
            {"Көрікті жерлер", "tourist attractions"},
    };

    private WebView map;
    private TextView offline;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Session.current(this) == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_scroll);
        Ui.setupToolbar(this, "Қонақүй туралы");
        LinearLayout content = findViewById(R.id.content);

        Screen.display(this, content, Prefs.hotelName(this), 38);
        Screen.caption(this, content, Prefs.hotelAddress(this));

        // Кірістірілген Google карта
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundResource(R.drawable.bg_stock);
        frame.setClipToOutline(true);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 300));
        flp.setMargins(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), 0);
        content.addView(frame, flp);
        map = new WebView(this);
        offline = new TextView(this);
        offline.setTextAppearance(R.style.Text_Hotel_Body);
        offline.setText("Картаны көрсету үшін интернет керек.\nТөмендегі «Google Maps-та ашу» батырмасы "
                + "офлайн карталармен де жұмыс істейді.");
        offline.setPadding(Ui.dp(this, 20), Ui.dp(this, 20), Ui.dp(this, 20), Ui.dp(this, 20));
        offline.setVisibility(android.view.View.GONE);
        frame.addView(map, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        frame.addView(offline, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        setupMap();

        LinearLayout r = Screen.kpiRow(this, content);
        Screen.kpi(this, r, Prefs.checkinTime(this), "қоныстану", getColor(R.color.ink));
        Screen.kpi(this, r, Prefs.checkoutTime(this), "шығу", getColor(R.color.ink));

        Screen.outlineButton(this, content, "Маршрут құру", v -> open(Uri.parse(
                "https://www.google.com/maps/dir/?api=1&destination=" + latLng()
                        + "&travelmode=driving")));
        Screen.outlineButton(this, content, "Google Maps-та ашу", v -> open(Uri.parse("geo:"
                + latLng() + "?q=" + latLng() + "(" + Uri.encode(Prefs.hotelName(this)) + ")")));
        Screen.outlineButton(this, content, "Қонақүйге қоңырау · " + Prefs.hotelPhone(this),
                v -> Ui.dial(this, Prefs.hotelPhone(this)));
        Screen.outlineButton(this, content, "Мекенжайды бөлісу", v -> Ui.share(this,
                Prefs.hotelName(this), Prefs.hotelName(this) + "\n" + Prefs.hotelAddress(this)
                        + "\n" + mapLink(this)));

        Screen.section(this, content, "Жақын маңда");
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.VERTICAL);
        chips.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        content.addView(chips);
        LinearLayout row = null;
        for (int i = 0; i < NEARBY.length; i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams lp = Screen.matchWrap();
                lp.topMargin = Ui.dp(this, 8);
                chips.addView(row, lp);
            }
            String[] n = NEARBY[i];
            TextView chip = Ui.chip(this, n[0], getColor(R.color.accent_2));
            chip.setTextSize(14);
            chip.setPadding(Ui.dp(this, 14), Ui.dp(this, 9), Ui.dp(this, 14), Ui.dp(this, 9));
            chip.setOnClickListener(v -> open(Uri.parse("geo:" + latLng() + "?q="
                    + Uri.encode(n[1]))));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            row.addView(chip, lp);
        }
        Screen.caption(this, content, "Басу: Google Maps-та қонақүйге ең жақын орындар ашылады.");
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupMap() {
        WebSettings ws = map.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        map.setBackgroundColor(getColor(R.color.sheet));
        map.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                // картадағы сілтемелер (мысалы «Үлкен картада ашу») Google Maps-қа кетеді
                open(request.getUrl());
                return true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request.isForMainFrame()) {
                    offline.setVisibility(android.view.View.VISIBLE);
                    map.setVisibility(android.view.View.INVISIBLE);
                }
            }
        });
        String src = "https://maps.google.com/maps?q=" + latLng() + "&z=16&hl=ru&output=embed";
        String html = "<html><head><meta name='viewport' content='width=device-width,"
                + "initial-scale=1'><style>html,body{margin:0;height:100%;background:#17161a}"
                + "iframe{border:0;width:100%;height:100%}</style></head><body>"
                + "<iframe src='" + src + "' allowfullscreen loading='lazy'></iframe></body></html>";
        map.loadDataWithBaseURL("https://maps.google.com", html, "text/html", "UTF-8", null);
    }

    private String latLng() {
        return Prefs.hotelLat(this) + "," + Prefs.hotelLng(this);
    }

    /** Ваучер мен шотқа арналған қысқа карта сілтемесі. */
    static String mapLink(android.content.Context c) {
        return String.format(Locale.US, "https://maps.google.com/?q=%s,%s",
                Prefs.hotelLat(c), Prefs.hotelLng(c));
    }

    private void open(Uri uri) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException e) {
            // Google Maps орнатылмаса — браузер арқылы
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                        "https://www.google.com/maps/search/?api=1&query=" + latLng())));
            } catch (ActivityNotFoundException e2) {
                Toast.makeText(this, "Картаны ашатын қосымша жоқ", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (map != null) {
            map.destroy();
        }
        super.onDestroy();
    }
}
