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
import android.widget.Toast;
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
  /** 아이콘이나 측면 버튼으로 다시 열면 언제나 바로 듣는다. */
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (Intent.ACTION_MAIN.equals(i.getAction()) && loaded && missing().length == 0) { quiet = 0; js("onOpen()"); } }
  @Override protected void onStop() { super.onStop(); front = false; hush(true); }
  @Override protected void onDestroy() { if (ear != null) ear.destroy(); web.destroy(); web = null; super.onDestroy(); }
  @Override public void onBackPressed() { web.evaluateJavascript("(()=>{const c=document.body.classList,s=c.contains('sets')||c.contains('type');c.remove('sets','type');return unpick()||s})()", new ValueCallback<String>() { @Override public void onReceiveValue(String v) { if (!"true".equals(v)) finish(); } }); }
  @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
    if (c == 7) { js("onGot()"); return; }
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
    /** 시계 앱을 열고, 찾을 알람의 시각과 이름을 잠깐 띄운다. */
    @JavascriptInterface public void openClock(String title, double at) { ui.removeCallbacks(fresh); clockNew = false; quiet = System.currentTimeMillis() + 60000; final String m = new java.text.SimpleDateFormat("a h:mm", Locale.KOREA).format(new Date((long) at)) + "  " + title; ui.post(new Runnable() { public void run() { Toast.makeText(MainActivity.this, m, Toast.LENGTH_LONG).show(); } }); try { startActivity(showAlarms()); } catch (Exception e) { } }
    // 말로 시킨 일
    boolean start(Intent i) { try { ui.removeCallbacks(fresh); quiet = System.currentTimeMillis() + 60000; startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Exception e) { android.util.Log.e("malil", "start", e); return false; } }
    @JavascriptInterface public boolean can(String p) { return has(p); }
    @JavascriptInterface public void need(final String list) { ui.post(new Runnable() { @Override public void run() { String[] a = list.split(","); for (int i = 0; i < a.length; i++) a[i] = "android.permission." + a[i]; requestPermissions(a, 7); } }); }
    @JavascriptInterface public String apps() {
      JSONArray a = new JSONArray(); android.content.pm.PackageManager pm = getPackageManager();
      for (android.content.pm.ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) try { a.put(new JSONObject().put("n", r.loadLabel(pm).toString()).put("p", r.activityInfo.packageName)); } catch (Exception e) { } return a.toString();
    }
    @JavascriptInterface public boolean open(String pkg) { Intent i = getPackageManager().getLaunchIntentForPackage(pkg); return i != null && start(i); }
    @JavascriptInterface public boolean view(String uri, String pkg) { Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(uri)); if (pkg.length() > 0) i.setPackage(pkg); return start(i); }
    @JavascriptInterface public boolean share(String text, String pkg) { Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text); return start(pkg.length() > 0 ? i.setPackage(pkg) : Intent.createChooser(i, null)); }
    @JavascriptInterface public boolean search(String q, String pkg) { return start(new Intent(Intent.ACTION_SEARCH).setPackage(pkg).putExtra(SearchManager.QUERY, q)); }
    @JavascriptInterface public boolean playFrom(String q, String pkg) { return start(new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(pkg).putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*").putExtra(SearchManager.QUERY, q)); }
    @JavascriptInterface public String people() {
      JSONArray a = new JSONArray(); if (!has("READ_CONTACTS")) return "[]";
      try { android.database.Cursor c = getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, new String[]{"display_name", "data1"}, null, null, null); while (c.moveToNext()) if (c.getString(0) != null && c.getString(1) != null) a.put(new JSONObject().put("n", c.getString(0)).put("t", c.getString(1).replaceAll("[^0-9+]", ""))); c.close(); } catch (Exception e) { android.util.Log.e("malil", "people", e); } return a.toString();
    }
    @JavascriptInterface public boolean call(String num, boolean speaker) { Uri u = Uri.fromParts("tel", num, null); return start(has("CALL_PHONE") ? new Intent(Intent.ACTION_CALL, u).putExtra("android.telecom.extra.START_CALL_WITH_SPEAKERPHONE", speaker) : new Intent(Intent.ACTION_DIAL, u)); }
    @JavascriptInterface public boolean sms(String num, String body) { return start(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", num, null)).putExtra("sms_body", body)); }
    @JavascriptInterface public void tip(final String t) { ui.post(new Runnable() { @Override public void run() { Toast.makeText(MainActivity.this, t, Toast.LENGTH_LONG).show(); } }); }
    @JavascriptInterface public void find(final String q) { new Thread() { @Override public void run() { String r = "null"; try { List<android.location.Address> l = new android.location.Geocoder(MainActivity.this, Locale.KOREA).getFromLocationName(q, 1); if (l != null && !l.isEmpty()) r = new JSONObject().put("lat", l.get(0).getLatitude()).put("lng", l.get(0).getLongitude()).put("full", l.get(0).getAddressLine(0)).toString(); } catch (Exception e) { android.util.Log.e("malil", "find", e); } js("onFind(" + r + ")"); } }.start(); }
    @JavascriptInterface public boolean timer(int sec) { return start(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, sec).putExtra(AlarmClock.EXTRA_SKIP_UI, true)); }
    @JavascriptInterface public void media(String k) { android.media.AudioManager m = (android.media.AudioManager) getSystemService(AUDIO_SERVICE); int c = k.equals("next") ? 87 : k.equals("prev") ? 88 : k.equals("play") ? 126 : 127; m.dispatchMediaKeyEvent(new android.view.KeyEvent(0, c)); m.dispatchMediaKeyEvent(new android.view.KeyEvent(1, c)); }
    @JavascriptInterface public void vol(int n) { android.media.AudioManager m = (android.media.AudioManager) getSystemService(AUDIO_SERVICE); int max = m.getStreamMaxVolume(3), v = n >= 9 ? max : n <= -9 ? 0 : Math.max(0, Math.min(max, m.getStreamVolume(3) + n)); m.setStreamVolume(3, v, 1); }
    /** 진동·소리는 바로 바뀐다. 무음은 방해 금지 접근을 한 번 허용해야 한다. */
    @JavascriptInterface public boolean ring(String v) {
      try { ((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).setRingerMode(v.equals("vib") ? 1 : v.equals("off") ? 0 : 2); return true; }
      catch (SecurityException e) { start(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); return false; }
    }
    @JavascriptInterface public boolean torch(boolean on) {
      try { android.hardware.camera2.CameraManager m = (android.hardware.camera2.CameraManager) getSystemService(CAMERA_SERVICE); for (String id : m.getCameraIdList()) if (Boolean.TRUE.equals(m.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE))) { m.setTorchMode(id, on); return true; } } catch (Exception e) { android.util.Log.e("malil", "torch", e); } return false;
    }
    /** 와이파이·블루투스는 앱이 직접 켜고 끌 수 없어서 바로 누를 수 있는 화면을 연다. */
    @JavascriptInterface public void set(String v) {
      String a = v.equals("wifi") ? (Build.VERSION.SDK_INT >= 29 ? "android.settings.panel.action.WIFI" : Settings.ACTION_WIFI_SETTINGS) : v.equals("bt") ? Settings.ACTION_BLUETOOTH_SETTINGS : v.equals("hot") ? "android.settings.TETHER_SETTINGS" : v.equals("air") ? Settings.ACTION_AIRPLANE_MODE_SETTINGS : v.equals("data") ? "android.settings.DATA_USAGE_SETTINGS" : v.equals("disp") ? Settings.ACTION_DISPLAY_SETTINGS : v.equals("bat") ? Intent.ACTION_POWER_USAGE_SUMMARY : Settings.ACTION_LOCATION_SOURCE_SETTINGS;
      if (!start(new Intent(a))) start(new Intent(Settings.ACTION_SETTINGS));
    }
    @JavascriptInterface public void ask() { ui.post(new Runnable() { @Override public void run() { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); } }); }
  }
}
