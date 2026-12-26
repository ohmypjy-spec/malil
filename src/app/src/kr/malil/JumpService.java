package kr.malil;
import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.accessibility.*;
import java.util.*;
/** 시계 앱을 열었을 때 방금 넣은 알람까지 목록을 내려 테두리로 표시한다. 말만해에서 "보기"를 누른 뒤 12초 동안만 움직인다. */
public class JumpService extends AccessibilityService {
  static String title = ""; static int min; static long until;
  static void aim(String t, long at) { Calendar k = Calendar.getInstance(); k.setTimeInMillis(at); title = t == null ? "" : t.trim(); min = k.get(Calendar.HOUR_OF_DAY) * 60 + k.get(Calendar.MINUTE); until = SystemClock.elapsedRealtime() + 12000; }
  static boolean on(Context c) { String s = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES); return s != null && s.contains(c.getPackageName() + "/"); }
  final Handler ui = new Handler(Looper.getMainLooper()); boolean wait; int still; String seen = ""; long job; View frame;
  final Runnable look = new Runnable() { @Override public void run() { wait = false; try { step(); } catch (Exception e) { android.util.Log.e("malil", "jump", e); } } };
  @Override public void onAccessibilityEvent(AccessibilityEvent e) { if (SystemClock.elapsedRealtime() < until) later(250); }
  @Override public void onInterrupt() { }
  @Override public boolean onUnbind(android.content.Intent i) { ui.removeCallbacksAndMessages(null); clear(); return super.onUnbind(i); }
  void later(long ms) { if (wait) return; wait = true; ui.postDelayed(look, ms); }

  void step() {
    if (SystemClock.elapsedRealtime() >= until) return; if (job != until) { job = until; still = 0; seen = ""; }
    AccessibilityNodeInfo root = getRootInActiveWindow(); if (root == null || !"com.sec.android.app.clockpackage".contentEquals(String.valueOf(root.getPackageName()))) { later(300); return; }
    AccessibilityNodeInfo list = scroller(root), row = find(root, list);
    if (row != null) {
      Rect r = new Rect(), b = new Rect(); row.getBoundsInScreen(r); (list == null ? root : list).getBoundsInScreen(b);
      // 화면 끝에 걸쳐 있으면 조금 더 보이게 한다
      if ((r.top < b.top + 4 || r.bottom > b.bottom - 4) && still < 3) { still++; row.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.getId()); later(400); return; }
      until = 0; mark(r); return;
    }
    String now = list == null ? "" : text(list, 0); if (now.equals(seen)) still++; else { still = 0; seen = now; }
    if (still > 4) { until = 0; return; } // 끝까지 봤는데 없으면 그만둔다
    if (list != null) list.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD); later(450);
  }
  AccessibilityNodeInfo scroller(AccessibilityNodeInfo n) {
    AccessibilityNodeInfo best = null; int area = 0; ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<AccessibilityNodeInfo>(); q.add(n);
    while (!q.isEmpty()) { AccessibilityNodeInfo x = q.poll(); String c = String.valueOf(x.getClassName()); if (x.isScrollable() && x.isVisibleToUser() && !c.contains("ViewPager") && !c.contains("HorizontalScroll")) { Rect r = new Rect(); x.getBoundsInScreen(r); if (r.width() * r.height() > area) { area = r.width() * r.height(); best = x; } } for (int i = 0; i < x.getChildCount(); i++) { AccessibilityNodeInfo k = x.getChild(i); if (k != null) q.add(k); } }
    return best;
  }
  static String text(AccessibilityNodeInfo n, int d) { StringBuilder b = new StringBuilder(); if (n.getText() != null) b.append(n.getText()).append(' '); if (n.getContentDescription() != null) b.append(n.getContentDescription()).append(' '); if (d < 12) for (int i = 0; i < n.getChildCount(); i++) { AccessibilityNodeInfo k = n.getChild(i); if (k != null) b.append(text(k, d + 1)); } return b.toString(); }
  /** 시각과 이름이 모두 맞는 줄을 찾는다. 이름을 못 읽으면 시각만 맞는 줄을 쓴다. */
  AccessibilityNodeInfo find(AccessibilityNodeInfo root, AccessibilityNodeInfo list) {
    AccessibilityNodeInfo half = null; AccessibilityNodeInfo from = list == null ? root : list;
    for (int i = 0; i < from.getChildCount(); i++) { AccessibilityNodeInfo r = from.getChild(i); if (r == null || !r.isVisibleToUser()) continue; int k = Match.row(text(r, 0), title, min); if (k == 2) return r; if (k == 1 && half == null) half = r; }
    return title.isEmpty() || title.equals("알람") || title.equals("기상") ? half : null;
  }
  void mark(Rect r) {
    clear(); final WindowManager w = (WindowManager) getSystemService(WINDOW_SERVICE); float d = getResources().getDisplayMetrics().density; GradientDrawable g = new GradientDrawable(); g.setCornerRadius(22 * d); g.setStroke((int) (3 * d), 0xFFF2602F);
    View v = new View(this); v.setBackground(g); WindowManager.LayoutParams p = new WindowManager.LayoutParams(r.width(), r.height(), r.left, r.top, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT); p.gravity = Gravity.TOP | Gravity.LEFT;
    w.addView(v, p); frame = v; ui.postDelayed(new Runnable() { @Override public void run() { clear(); } }, 2500);
  }
  void clear() { if (frame == null) return; try { ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(frame); } catch (Exception e) { } frame = null; }
}
