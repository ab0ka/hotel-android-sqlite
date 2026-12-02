package com.example.hotel;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.util.Log;

import androidx.core.content.FileProvider;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Құжаттар: брондау QR коды және PDF шот (android.graphics.pdf.PdfDocument).
 * PDF кэшке жазылып, FileProvider арқылы басқа қосымшаға (WhatsApp, пошта) беріледі.
 */
public final class Documents {

    private static final String TAG = "HOTEL_DOCS";
    private static final int GOLD = 0xFFB08D57;
    private static final int INK = 0xFF1C1A17;
    private static final int MUTED = 0xFF7A746B;
    private static final int RULE = 0xFFE4DDD0;

    private Documents() {
    }

    /** QR мәтіні: брондау коды, қонақ, нөмір, күндер — ресепшн бір қарағанда тексереді. */
    public static String qrText(Context c, Booking b) {
        return Prefs.hotelName(c) + "|" + b.code() + "|" + b.getGuest() + "|№" + b.getRoomNumber()
                + "|" + b.getCheckin() + "|" + b.getCheckout();
    }

    /** QR кодты Bitmap ретінде құрады (ZXing). Қате болса null. */
    public static Bitmap qr(String text, int size, int dark, int light) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, 0);
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
            int[] px = new int[size * size];
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    px[y * size + x] = m.get(x, y) ? dark : light;
                }
            }
            return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888);
        } catch (Exception e) {
            Log.e(TAG, "QR қатесі", e);
            return null;
        }
    }

    /** PDF шот құрып, бөлісу терезесін ашады. */
    public static void shareInvoicePdf(Context c, DbHelper db, Booking b) {
        try {
            File f = invoicePdf(c, db, b);
            Uri uri = FileProvider.getUriForFile(c, c.getPackageName() + ".files", f);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/pdf");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, Prefs.hotelName(c) + ": шот " + b.code());
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            c.startActivity(Intent.createChooser(send, "PDF шот"));
        } catch (IOException e) {
            Log.e(TAG, "PDF қатесі", e);
            android.widget.Toast.makeText(c, "PDF жасалмады: " + e.getMessage(),
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    /** A4 PDF шот: тақырып, қонақ, жолдар (тұру, қызметтер, жеңілдік), жиыны, QR. */
    public static File invoicePdf(Context c, DbHelper db, Booking b) throws IOException {
        PdfDocument doc = new PdfDocument();
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(595, 842, 1).create());
        Canvas cv = page.getCanvas();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Typeface serif = Typeface.create(Typeface.SERIF, Typeface.NORMAL);
        Typeface sans = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL);
        Typeface sansBold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
        float left = 56;
        float right = 595 - 56;

        // Жоғарғы алтын жолақ пен атауы
        p.setColor(GOLD);
        cv.drawRect(0, 0, 595, 6, p);
        p.setTypeface(serif);
        p.setTextSize(30);
        p.setColor(INK);
        cv.drawText(Prefs.hotelName(c), left, 70, p);
        p.setTypeface(sans);
        p.setTextSize(10);
        p.setColor(MUTED);
        cv.drawText(Prefs.hotelAddress(c) + "  ·  " + Prefs.hotelPhone(c), left, 88, p);

        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(GOLD);
        p.setTypeface(sansBold);
        p.setTextSize(11);
        p.setLetterSpacing(0.15f);
        cv.drawText("ШОТ / INVOICE", right, 62, p);
        p.setLetterSpacing(0);
        p.setColor(INK);
        p.setTypeface(serif);
        p.setTextSize(18);
        cv.drawText(b.code(), right, 84, p);
        p.setTextAlign(Paint.Align.LEFT);

        line(cv, p, left, right, 112);

        // Қонақ пен тұрақ
        float y = 140;
        y = kv(cv, p, left, y, "Қонақ", b.getGuest() + (b.getPhone().isEmpty() ? "" : ", " + b.getPhone()));
        y = kv(cv, p, left, y, "Нөмір", "№" + b.getRoomNumber() + " · " + b.getRoomCategory());
        y = kv(cv, p, left, y, "Келу", Dates.pretty(b.getCheckin()) + ", " + (b.getArrival().isEmpty()
                ? Prefs.checkinTime(c) : b.getArrival()));
        y = kv(cv, p, left, y, "Кету", Dates.pretty(b.getCheckout()) + ", " + Prefs.checkoutTime(c));
        y = kv(cv, p, left, y, "Тәулік / адам", b.getNights() + " / " + b.getPersons());
        y = kv(cv, p, left, y, "Күйі", b.statusTitle());

        Bitmap qr = qr(qrText(c, b), 220, INK, Color.WHITE);
        if (qr != null) {
            cv.drawBitmap(qr, null, new RectF(right - 110, 128, right, 238), p);
        }

        // Жолдар кестесі
        y = Math.max(y, 250) + 16;
        p.setTypeface(sansBold);
        p.setTextSize(9);
        p.setColor(MUTED);
        p.setLetterSpacing(0.12f);
        cv.drawText("АТАУЫ", left, y, p);
        p.setTextAlign(Paint.Align.RIGHT);
        cv.drawText("СОМАСЫ, ТГ", right, y, p);
        p.setTextAlign(Paint.Align.LEFT);
        p.setLetterSpacing(0);
        line(cv, p, left, right, y + 8);
        y += 28;

        List<DbHelper.Charge> charges = db.chargesOf(b.getId());
        int chargesSum = 0;
        for (DbHelper.Charge ch : charges) {
            chargesSum += ch.amount;
        }
        int roomPart = b.getCost() - b.getExtras() + b.getDiscount();
        y = item(cv, p, left, right, y, "Тұру: " + b.getNights() + " түн, №" + b.getRoomNumber(), roomPart);
        int serviceExtras = b.getExtras() - chargesSum;
        if (serviceExtras > 0) {
            y = item(cv, p, left, right, y, "Қызметтер: " + b.servicesText(), serviceExtras);
        }
        for (DbHelper.Charge ch : charges) {
            y = item(cv, p, left, right, y, ch.title + " (" + Dates.shortDate(ch.date) + ")", ch.amount);
        }
        if (b.getDiscount() > 0) {
            y = item(cv, p, left, right, y, "Жеңілдік" + (b.getPromo().isEmpty() ? ""
                    : ", промокод " + b.getPromo()), -b.getDiscount());
        }
        line(cv, p, left, right, y - 6);
        y += 18;

        // Жиыны
        p.setTypeface(serif);
        p.setTextSize(22);
        p.setColor(INK);
        cv.drawText("Барлығы", left, y, p);
        p.setTextAlign(Paint.Align.RIGHT);
        cv.drawText(RoomAdapter.money(b.getCost()) + " тг", right, y, p);
        p.setTextAlign(Paint.Align.LEFT);
        y += 26;
        y = kvRight(cv, p, left, right, y, "Төленді", RoomAdapter.money(b.getPaid()) + " тг", INK);
        y = kvRight(cv, p, left, right, y, "Қалдық", RoomAdapter.money(b.balance()) + " тг",
                b.balance() > 0 ? 0xFFC0533A : 0xFF2C7556);

        // Аяғы
        p.setTypeface(serif);
        p.setTextSize(14);
        p.setColor(GOLD);
        cv.drawText("Рақмет! Сізді қайта күтеміз.", left, 760, p);
        p.setTypeface(sans);
        p.setTextSize(8.5f);
        p.setColor(MUTED);
        cv.drawText("Құжат " + Dates.pretty(Dates.today()) + " күні «Қонақүй Pro» қосымшасында жасалды. "
                + "QR кодта брондау коды мен күндері бар.", left, 780, p);
        p.setColor(GOLD);
        cv.drawRect(0, 836, 595, 842, p);

        doc.finishPage(page);
        File dir = new File(c.getCacheDir(), "share");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Қалта құрылмады");
        }
        File f = new File(dir, "Шот_" + b.code() + ".pdf");
        try (FileOutputStream out = new FileOutputStream(f)) {
            doc.writeTo(out);
        } finally {
            doc.close();
        }
        Log.i(TAG, "PDF шот: " + f.getName() + ", " + f.length() + " байт");
        return f;
    }

    private static void line(Canvas cv, Paint p, float l, float r, float y) {
        p.setColor(RULE);
        p.setStrokeWidth(0.8f);
        cv.drawLine(l, y, r, y, p);
    }

    private static float kv(Canvas cv, Paint p, float x, float y, String k, String v) {
        Typeface prev = p.getTypeface();
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        p.setTextSize(9);
        p.setColor(MUTED);
        cv.drawText(k.toUpperCase(), x, y, p);
        p.setTextSize(12);
        p.setColor(INK);
        cv.drawText(v, x + 100, y, p);
        p.setTypeface(prev);
        return y + 20;
    }

    private static float kvRight(Canvas cv, Paint p, float l, float r, float y, String k, String v,
                                 int color) {
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        p.setTextSize(12);
        p.setColor(MUTED);
        cv.drawText(k, l, y, p);
        p.setColor(color);
        p.setTextAlign(Paint.Align.RIGHT);
        cv.drawText(v, r, y, p);
        p.setTextAlign(Paint.Align.LEFT);
        return y + 20;
    }

    private static float item(Canvas cv, Paint p, float l, float r, float y, String title, int amount) {
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        p.setTextSize(12);
        p.setColor(INK);
        cv.drawText(title, l, y, p);
        p.setTextAlign(Paint.Align.RIGHT);
        cv.drawText((amount < 0 ? "−" : "") + RoomAdapter.money(Math.abs(amount)), r, y, p);
        p.setTextAlign(Paint.Align.LEFT);
        line(cv, p, l, r, y + 9);
        return y + 26;
    }
}
