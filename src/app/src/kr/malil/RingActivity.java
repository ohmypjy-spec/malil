package kr.malil;
import android.app.Activity;
import android.content.Intent;
import android.os.*;
import android.view.*;
import android.widget.*;
public class RingActivity extends Activity {
  static RingActivity now; TextView name;
  TextView text(String s, int sp, LinearLayout box) { TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(0xFF1D0D06); t.setGravity(Gravity.CENTER); box.addView(t, -1, -2); return t; }
  Button button(String s, int bg, int fg, LinearLayout box) {
    Button b = new Button(this); b.setText(s); b.setTextSize(22); b.setTextColor(fg); b.setAllCaps(false); android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(bg); g.setCornerRadius(60); b.setBackground(g);
    float d = getResources().getDisplayMetrics().density; LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, (int) (72 * d)); p.topMargin = (int) (16 * d); box.addView(b, p); return b;
  }
  @Override protected void onCreate(Bundle s) {
    super.onCreate(s); now = this;
    try { Activity.class.getMethod("setShowWhenLocked", boolean.class).invoke(this, true); Activity.class.getMethod("setTurnScreenOn", boolean.class).invoke(this, true); } catch (Exception e) { }
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    getWindow().setStatusBarColor(0xFFFF6F43); getWindow().setNavigationBarColor(0xFFFF6F43);
    int p = (int) (28 * getResources().getDisplayMetrics().density); LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); b.setGravity(Gravity.CENTER); b.setPadding(p, p, p, p); b.setBackgroundColor(0xFFFF6F43);
    java.util.Calendar k = java.util.Calendar.getInstance(); text(String.format("%d:%02d", k.get(java.util.Calendar.HOUR_OF_DAY), k.get(java.util.Calendar.MINUTE)), 84, b); name = text("", 30, b); name.setPadding(0, 0, 0, p); fill(getIntent());
    button("끄기", 0xFF1D0D06, 0xFFFFFFFF, b).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Ring.stop(RingActivity.this); finish(); } });
    button("5분 뒤 다시", 0xFFFFE0D4, 0xFF1D0D06, b).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Ring.nap(RingActivity.this, name.getText().toString()); finish(); } });
    setContentView(b);
    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() { finish(); } }, 300000L);
  }
  void fill(Intent i) { String t = i.getStringExtra("title"); name.setText(t == null ? "알람" : t); }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); fill(i); }
  @Override protected void onDestroy() { if (now == this) now = null; super.onDestroy(); }
}
