package kr.malil;
/** 시계 앱 한 줄의 글자가 찾는 알람인지 본다. 안드로이드 기능을 쓰지 않아 따로 시험할 수 있다. */
class Match {
  /** 2: 시각과 이름이 맞음, 1: 시각만 맞음, 0: 아님 */
  static int row(String text, String title, int min) {
    String s = text.replaceAll("[\\u200e\\u200f]", "").replaceAll("[\\s\\u202f]+", " "), t = s.replace(" ", ""); int h = min / 60, m = min % 60, h12 = h % 12 == 0 ? 12 : h % 12; String mm = m < 10 ? "0" + m : "" + m; boolean am = t.contains("오전") || t.contains("AM"), pm = t.contains("오후") || t.contains("PM"), time;
    if (am || pm) time = (h < 12 ? am : pm) && (has(s, h12 + ":" + mm) || has(s, (h12 < 10 ? "0" : "") + h12 + ":" + mm) || t.contains((h < 12 ? "오전" : "오후") + h12 + "시" + (m == 0 ? "" : m + "분")));
    else time = has(s, h + ":" + mm) || has(s, (h < 10 ? "0" : "") + h + ":" + mm) || has(t, h + "시" + (m == 0 ? "" : m + "분"));
    if (!time) return 0; String n = title.replaceAll("\\s+", ""); return !n.isEmpty() && t.contains(n) ? 2 : 1;
  }
  /** 앞뒤에 다른 숫자가 붙지 않은 것만: 1:30이 11:30에 걸리지 않게 */
  static boolean has(String t, String k) { for (int i = t.indexOf(k); i >= 0; i = t.indexOf(k, i + 1)) { boolean a = i == 0 || !Character.isDigit(t.charAt(i - 1)), b = i + k.length() >= t.length() || !Character.isDigit(t.charAt(i + k.length())); if (a && b) return true; } return false; }
}
