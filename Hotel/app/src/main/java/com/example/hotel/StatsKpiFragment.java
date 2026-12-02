package com.example.hotel;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

/**
 * Қонақүй бизнесінің негізгі көрсеткіштері (KPI), соңғы 30 күн:
 *   Occupancy — толымдылық, %;
 *   ADR       — бір сатылған түннің орташа бағасы;
 *   RevPAR    — бір нөмірге бір күнде түскен табыс (ADR × Occupancy);
 *   ALOS      — орташа тұру ұзақтығы.
 * Сонымен қатар: 14 күндік болжам, айлар бойынша табыс, санаттар бойынша табыс.
 */
public class StatsKpiFragment extends Fragment {

    private static final String TAG = "HOTEL_FRAG";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        ScrollView scroll = new ScrollView(requireContext());
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, Ui.dp(requireContext(), 40));
        scroll.addView(content);
        return scroll;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        LinearLayout content = (LinearLayout) ((ScrollView) view).getChildAt(0);
        android.content.Context c = requireContext();
        DbHelper db = new DbHelper(c);

        String today = Dates.today();
        String from = Dates.addDays(today, -30);
        int occ = db.occupancyPct(from, today);
        int adr = db.adr(from, today);
        int revpar = db.revpar(from, today);
        long revenue = db.revenueBetween(from, today);
        int nextOcc = db.occupancyPct(today, Dates.addDays(today, 30));

        Screen.display(c, content, RoomAdapter.money((int) revenue) + " тг", 40)
                .setTextColor(c.getColor(R.color.accent_2));
        Screen.caption(c, content, "соңғы 30 күнде келген қонақтардан табыс");

        LinearLayout r1 = Screen.kpiRow(c, content);
        Screen.kpi(c, r1, occ + " %", "толымдылық (Occupancy)", c.getColor(R.color.ink));
        Screen.kpi(c, r1, RoomAdapter.money(adr), "ADR, тг / түн", c.getColor(R.color.ink));
        LinearLayout r2 = Screen.kpiRow(c, content);
        Screen.kpi(c, r2, RoomAdapter.money(revpar), "RevPAR, тг", c.getColor(R.color.ink));
        Screen.kpi(c, r2, RoomAdapter.decimal(db.averageStay()), "орташа тұру, тәулік",
                c.getColor(R.color.ink));
        LinearLayout r3 = Screen.kpiRow(c, content);
        int debt = db.outstanding();
        Screen.kpi(c, r3, RoomAdapter.money(debt), "төленбеген, тг",
                c.getColor(debt > 0 ? R.color.warm : R.color.stain_2));
        Screen.kpi(c, r3, String.valueOf(db.cancelledCount()), "бас тарту", c.getColor(R.color.ink));

        Screen.section(c, content, "Келесі 14 күн · болжам " + nextOcc + " % (30 күн)");
        ForecastView forecast = new ForecastView(c);
        LinearLayout.LayoutParams lp = Screen.matchWrap();
        lp.setMargins(Ui.dp(c, 16), 0, Ui.dp(c, 16), 0);
        content.addView(forecast, lp);
        forecast.setData(db.occupancyForecast(14), today);
        Screen.caption(c, content, "Жасыл: 80 %-дан жоғары — бағаны көтеруге болады. "
                + "Сары: 40 %-дан төмен — жеңілдік немесе жарнама керек.");

        Screen.section(c, content, "Айлар бойынша табыс");
        LinearLayout months = Screen.barPanel(c, content);
        StatsViews.fillBars(c, months, db.monthlyRevenue(6), false);

        Screen.section(c, content, "Санаттар бойынша табыс");
        LinearLayout cats = Screen.barPanel(c, content);
        StatsViews.fillBars(c, cats, db.revenueByCategory(), false);

        Screen.section(c, content, "Қосымша қызметтер");
        LinearLayout extra = Screen.panel(c, content);
        StatsViews.addPair(c, extra, "Таңғы ас пен трансфер, тг", RoomAdapter.money(db.extrasRevenue()));
        StatsViews.addPair(c, extra, "Қайта келген қонақтар", String.valueOf(db.repeatGuests()));
        StatsViews.addPair(c, extra, "Бүгін бос емес нөмір", db.busyRooms() + " / " + db.count());

        Log.i(TAG, "KPI: occ " + occ + " %, ADR " + adr + ", RevPAR " + revpar + ", табыс " + revenue);
    }
}
