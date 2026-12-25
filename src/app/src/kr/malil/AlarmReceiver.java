package kr.malil;
import android.content.*;
public class AlarmReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    String a = String.valueOf(i.getAction()), t = i.getStringExtra("title"); if (t == null || t.isEmpty()) t = "알람";
    if (a.equals("off")) Ring.stop(c); else if (a.equals("nap")) Ring.nap(c, t);
    else if (!a.equals("ring1") && !a.equals("ring2")) Ring.tidy(c, t);
    else { if (a.equals("ring1")) Cal.pref(c).edit().putLong("fired", i.getLongExtra("at", 0)).apply(); Ring.show(c, t); Ring.plan(c); }
  }
}
