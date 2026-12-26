package kr.malil;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.speech.*;
import android.view.View;
import android.webkit.*;
import org.json.*;
import java.util.*;
public class MainActivity extends Activity {
  WebView web; SpeechRecognizer ear; boolean loaded, asked, front; long quiet;
  final Handler ui = new Handler(Looper.getMainLooper());
  void js(final String s) { ui.post(new Runnable() { @Override public void run() { if (web != null) web.evaluateJavascript(s, null); } }); }
  void say(String kind, String text) { js("onSay(" + JSONObject.quote(kind) + "," + JSONObject.quote(text == null ? "" : text) + ")"); }
  boolean has(String p) { return checkSelfPermission("android.permission." + p) == 0; }
  String[] missing() { ArrayList<String> l = new ArrayList<String>(); for (String p : new String[]{"RECORD_AUDIO", "READ_CALENDAR", "WRITE_CALENDAR"}) if (!has(p)) l.add("android.permission." + p); if (Build.VERSION.SDK_INT >= 33 && !has("POST_NOTIFICATIONS")) l.add("android.permission.POST_NOTIFICATIONS"); return l.toArray(new String[0]); }

  @Override protected void onCreate(Bundle b) {
    boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    setTheme(dark ? android.R.style.Theme_DeviceDefault_NoActionBar : android.R.style.Theme_DeviceDefault_Light_NoActionBar);
    super.onCreate(b);
    getWindow().setStatusBarColor(dark ? 0xFF141110 : 0xFFFFFFFF); getWindow().setNavigationBarColor(dark ? 0xFF141110 : 0xFFFFFFFF);
    if (!dark) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | 0x10);
    web = new WebView(this); web.setBackgroundColor(dark ? 0xFF141110 : 0xFFFFFFFF);
    web.getSettings().setJavaScriptEnabled(true); web.getSettings().setDomStorageEnabled(true); web.getSettings().setTextZoom(100);
    web.setWebViewClient(new WebViewClient());
    // 꾹 누르기는 화면이 직접 처리한다. 글자 칸에서만 휴대폰의 붙여넣기 메뉴를 살려 둔다
    web.setHapticFeedbackEnabled(false); web.setOnLongClickListener(new View.OnLongClickListener() { @Override public boolean onLongClick(View v) { return web.getHitTestResult().getType() != WebView.HitTestResult.EDIT_TEXT_TYPE; } }); web.addJavascriptInterface(new Phone(), "Phone"); setContentView(web); web.loadUrl("file:///android_asset/index.html");
  }
  @Override protected void onStart() { super.onStart(); front = true; if (loaded && missing().length == 0 && System.currentTimeMillis() > quiet) js("onOpen()"); else if (loaded) js("onPerm()"); }
  @Override protected void onStop() { super.onStop(); front = false; hush(true); }
  @Override protected void onDestroy() { if (ear != null) ear.destroy(); web.destroy(); web = null; super.onDestroy(); }
  @Override public void onBackPressed() { web.evaluateJavascript("(()=>{const c=document.body.classList,s=c.contains('sets')||c.contains('type');c.remove('sets','type');return unpick()||s})()", new ValueCallback<String>() { @Override public void onReceiveValue(String v) { if (!"true".equals(v)) finish(); } }); }
  @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
    boolean cal = Cal.ok(this); js("onPerm()");
    if (cal) plan(); if (missing().length == 0) { full(); pin(); js("onOpen()"); }
  }
  void plan() { new Thread() { @Override public void run() { Ring.plan(getApplicationContext()); } }.start(); }
  /** 안드로이드 14부터 잠금 화면에 알람 화면을 띄우는 허용이 따로 있다. */
  void full() {
    if (Build.VERSION.SDK_INT < 34) return;
    try { if (!(Boolean) NotificationManager.class.getMethod("canUseFullScreenIntent").invoke(getSystemService(NOTIFICATION_SERVICE))) startActivity(new Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", Uri.parse("package:" + getPackageName()))); } catch (Exception e) { }
  }
  /** 처음 한 번, 홈 화면에 아이콘을 놓을지 묻는 창을 띄운다. */
  void pin() {
    boolean had = Cal.pref(this).getBoolean("pinned", false); if (had && Cal.pref(this).getBoolean("renamed", false)) return;
    Cal.pref(this).edit().putBoolean("pinned", true).putBoolean("renamed", true).apply();
    try {
      Class<?> m = Class.forName("android.content.pm.ShortcutManager"), i = Class.forName("android.content.pm.ShortcutInfo"), b = Class.forName("android.content.pm.ShortcutInfo$Builder");
      Object x = b.getConstructor(Context.class, String.class).newInstance(this, "mic");
      b.getMethod("setShortLabel", CharSequence.class).invoke(x, "말만해");
      b.getMethod("setIcon", android.graphics.drawable.Icon.class).invoke(x, android.graphics.drawable.Icon.createWithResource(this, R.mipmap.ic));
      b.getMethod("setIntent", Intent.class).invoke(x, new Intent(Intent.ACTION_MAIN).setClass(this, MainActivity.class));
      // 이미 홈 화면에 있는 아이콘은 이름만 새로 바꾼다
      if (had) { m.getMethod("updateShortcuts", List.class).invoke(getSystemService("shortcut"), Collections.singletonList(b.getMethod("build").invoke(x))); return; }
      quiet = System.currentTimeMillis() + 15000;
      m.getMethod("requestPinShortcut", i, IntentSender.class).invoke(getSystemService("shortcut"), b.getMethod("build").invoke(x), null);
    } catch (Exception e) { android.util.Log.e("malil", "pin", e); }
  }
  Intent showAlarms() { return new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK); }
  Intent day(long t) { return new Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time/" + t)).setPackage("com.samsung.android.calendar").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK); }
  boolean clockNew; long dayNew;
  /** 시계 앱은 새 알람 목록으로, 캘린더 앱은 방금 넣은 날짜로 미리 열어 두고 이 앱을 그대로 앞에 둔다. */
  final Runnable fresh = new Runnable() { @Override public void run() {
    if (!front) return;
    ArrayList<Intent> l = new ArrayList<Intent>(); if (clockNew) l.add(showAlarms()); if (dayNew > 0) l.add(day(dayNew)); clockNew = false; dayNew = 0;
    for (Intent i : l) try { quiet = System.currentTimeMillis() + 5000; startActivities(new Intent[]{i, new Intent(MainActivity.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)}); } catch (Exception e) { android.util.Log.e("malil", "fresh", e); }
  } };
  void later() { ui.removeCallbacks(fresh); ui.postDelayed(fresh, 1200); }
  void hush(boolean cancel) { if (ear != null) { if (cancel) { ear.cancel(); say("fail", "none"); } else ear.stopListening(); } }
  Intent speech() { return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L).putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName()); }
  void popup() { try { quiet = System.currentTimeMillis() + 60000; startActivityForResult(speech(), 9); } catch (Exception e) { say("fail", "off"); } }
  @Override protected void onActivityResult(int q, int r, Intent d) { quiet = System.currentTimeMillis() + 2000; ArrayList<String> l = d == null ? null : d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS); if (l != null && !l.isEmpty()) say("done", l.get(0)); else say("fail", "none"); }
  void listen() {
    if (!has("RECORD_AUDIO")) { say("fail", "perm"); if (!asked) { asked = true; requestPermissions(missing(), 1); } return; }
    if (!SpeechRecognizer.isRecognitionAvailable(this)) { popup(); return; }
    if (ear != null) ear.destroy();
    ear = SpeechRecognizer.createSpeechRecognizer(this);
    ear.setRecognitionListener(new RecognitionListener() {
      String got(Bundle b) { ArrayList<String> l = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); return l == null || l.isEmpty() ? "" : l.get(0); }
      @Override public void onPartialResults(Bundle b) { String s = got(b); if (!s.isEmpty()) say("part", s); }
      @Override public void onResults(Bundle b) { String s = got(b); if (s.isEmpty()) say("fail", "none"); else say("done", s); }
      @Override public void onError(int e) { if (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) say("fail", "none"); else if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) say("fail", "perm"); else if (hasWindowFocus()) popup(); else say("fail", "off"); }
      @Override public void onReadyForSpeech(Bundle b) { } @Override public void onBeginningOfSpeech() { } @Override public void onRmsChanged(float f) { js("onLevel(" + Math.max(0, Math.min(1, (f + 2) / 10)) + ")"); } @Override public void onBufferReceived(byte[] b) { } @Override public void onEndOfSpeech() { } @Override public void onEvent(int i, Bundle b) { }
    });
    ear.startListening(speech());
  }
  /** 화면(HTML)이 부르는 휴대폰 기능 */
  class Phone {
    String err(String c) { return "{\"error\":\"" + c + "\"}"; }
    @JavascriptInterface public void ready() { ui.post(new Runnable() { @Override public void run() { loaded = true; if (missing().length > 0) { asked = true; requestPermissions(missing(), 1); } else { pin(); js("onOpen()"); plan(); } } }); }
    @JavascriptInterface public void listen() { ui.post(new Runnable() { @Override public void run() { MainActivity.this.listen(); } }); }
    @JavascriptInterface public void hush() { ui.post(new Runnable() { @Override public void run() { MainActivity.this.hush(false); } }); }
    @JavascriptInterface public String list(double a, double b) { if (!Cal.ok(MainActivity.this)) return err("perm"); try { return Cal.list(MainActivity.this, (long) a, (long) b).toString(); } catch (Exception e) { return err("fail"); } }
    @JavascriptInterface public String add(String s) { if (!Cal.ok(MainActivity.this)) return err("perm"); try { String id = Cal.add(MainActivity.this, new JSONObject(s)); if (id == null) return err("nocal"); plan(); return new JSONObject().put("id", id).toString(); } catch (Exception e) { android.util.Log.e("malil", "add", e); return err("fail"); } }
    @JavascriptInterface public String move(String id, double inst, boolean one, double s, double e) { return edit(id, inst, one, false, s, e); }
    @JavascriptInterface public String del(String id, double inst, boolean one) { return edit(id, inst, one, true, 0, 0); }
    String edit(String id, double inst, boolean one, boolean del, double s, double e) { if (!Cal.ok(MainActivity.this)) return err("perm"); try { boolean ok = Cal.edit(MainActivity.this, id, (long) inst, one, del, (long) s, (long) e); plan(); return ok ? "{}" : err("fail"); } catch (Exception x) { android.util.Log.e("malil", "edit", x); return err("fail"); } }
    @JavascriptInterface public String alarms() { return Cal.pref(MainActivity.this).getString("alarms", "[]"); }
    @JavascriptInterface public void saveAlarms(String s) { Cal.pref(MainActivity.this).edit().putString("alarms", s).apply(); plan(); }
    @JavascriptInterface public void buzz() { ui.post(new Runnable() { @Override public void run() { web.setHapticFeedbackEnabled(true); web.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS, android.view.HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING); web.setHapticFeedbackEnabled(false); } }); }
    /** 요일로 넣은 한 번짜리 알람은 울린 뒤에 끄라고 알려 준다. */
    @JavascriptInterface public void cleanup(double at, String title) { ((AlarmManager) getSystemService(ALARM_SERVICE)).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, (long) at + 600000L, Ring.fire(MainActivity.this, 100 + (int) ((long) at / 60000L % 1000000L), title, (long) at)); }
    @JavascriptInterface public String cals() { JSONArray a = new JSONArray(); try { if (Cal.ok(MainActivity.this)) Cal.target(MainActivity.this, a); } catch (Exception e) { } return a.toString(); }
    @JavascriptInterface public void setCal(String id) { Cal.pref(MainActivity.this).edit().putString("cal", id).apply(); }
    @JavascriptInterface public boolean clock(int h, int m, String title, String days) {
      try {
        ArrayList<Integer> d = new ArrayList<Integer>(); JSONArray a = new JSONArray(days); for (int i = 0; i < a.length(); i++) d.add(a.getInt(i) + 1);
        Intent i = new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, m).putExtra(AlarmClock.EXTRA_MESSAGE, title).putExtra(AlarmClock.EXTRA_VIBRATE, true).putExtra(AlarmClock.EXTRA_SKIP_UI, true); if (!d.isEmpty()) i.putExtra(AlarmClock.EXTRA_DAYS, d);
        quiet = System.currentTimeMillis() + 15000; startActivity(i); clockNew = true; later(); return true;
      } catch (Exception e) { return false; }
    }
    @JavascriptInterface public void prime(final double t) { ui.post(new Runnable() { @Override public void run() { dayNew = (long) t; later(); } }); }
    @JavascriptInterface public void openEvent(String id, double s, double e) {
      ui.removeCallbacks(fresh);
      Intent i = new Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, Long.parseLong(id))).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, (long) s).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, (long) e).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
      quiet = System.currentTimeMillis() + 60000;
      try { startActivity(new Intent(i).setPackage("com.samsung.android.calendar")); } catch (Exception x) { try { startActivity(i); } catch (Exception y) { } }
    }
    /** 시계 앱을 열고, 접근성을 켰으면 그 알람까지 찾아간다. */
    @JavascriptInterface public void openClock(String title, double at) { ui.removeCallbacks(fresh); clockNew = false; quiet = System.currentTimeMillis() + 60000; if (JumpService.on(MainActivity.this)) JumpService.aim(title, (long) at); try { startActivity(showAlarms()); } catch (Exception e) { } }
    @JavascriptInterface public boolean canJump() { return JumpService.on(MainActivity.this); }
    @JavascriptInterface public void askJump() { quiet = System.currentTimeMillis() + 60000; try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); } catch (Exception e) { } }
    @JavascriptInterface public void ask() { ui.post(new Runnable() { @Override public void run() { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); } }); }
  }
}
