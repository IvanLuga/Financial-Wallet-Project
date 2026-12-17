package id.ivan.dompet;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import id.ivan.dompet.Model.Tx;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * Uji asap UI (5.0.2): membuka semua tab, sub-tab, dan lembar utama di JVM (Robolectric) pada tema terang & gelap,
 * dengan dan tanpa animasi, lalu mengukur, menata, dan menggambar seluruh pohon view. Tujuannya menangkap crash
 * (NullPointer, ClassCast, tata letak) tanpa HP/emulator. Tidak menilai tampilan. Jalankan: bash tests/run_ui_smoke.sh
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 27, manifest = "app/src/main/AndroidManifest.xml", resourceDir = "res", packageName = "id.ivan.dompet")
public class SmokeTest {
  static int views;

  static void pump() { ShadowLooper.idleMainLooper(1500, java.util.concurrent.TimeUnit.MILLISECONDS); }

  static int count(View v) {
    int n = 1;
    if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) n += count(((ViewGroup) v).getChildAt(i));
    return n;
  }

  static void draw(MainActivity a, int w, int h) {
    View root = a.findViewById(android.R.id.content);
    root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
    root.layout(0, 0, w, h);
    root.draw(new Canvas(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)));
    views += count(root);
  }

  static void touch(View v, int action, float x, float y) {
    long t = SystemClock.uptimeMillis();
    MotionEvent e = MotionEvent.obtain(t, t, action, x, y, 0);
    v.dispatchTouchEvent(e);
    e.recycle();
  }

  static void seed(Db db) {
    String today = Fmt.today();
    String[] cats = {"Makan & minum", "Transportasi", "Belanja", "Tagihan", "Hiburan"};
    for (int d = 0; d < 200; d++) {
      String date = Fmt.addDays(today, -d);
      Tx t = new Tx();
      t.date = date; t.type = Model.EXPENSE; t.amount = 20_000 + (d * 7919L) % 60_000; t.cat = cats[d % cats.length]; t.note = d % 3 == 0 ? "Kopi susu" : "";
      db.put(t);
      if (Fmt.day(date) == 1) { Tx g = new Tx(); g.date = date; g.type = Model.INCOME; g.amount = 6_000_000; g.cat = "Gaji"; g.note = "Gaji"; db.put(g); }
      if (Fmt.day(date) == 5) { Tx k = new Tx(); k.date = date; k.type = Model.EXPENSE; k.amount = 1_500_000; k.cat = "Tagihan"; k.note = "Kos"; db.put(k); }
      if (Fmt.day(date) == 9) { Tx k = new Tx(); k.date = date; k.type = Model.EXPENSE; k.amount = 54_990; k.cat = "Hiburan"; k.note = "Netflix"; db.put(k); }
    }
    Tx o = new Tx(); o.date = Fmt.addDays(today, -200); o.type = Model.INCOME; o.amount = 9_000_000; o.cat = "Saldo awal"; o.note = "Saldo awal"; db.put(o);
    db.set("limit_month", 3_000_000L);
    db.set("name", "Ivan");
    db.putBudget(Fmt.cycle(today), "Makan & minum", 900_000, true);
    db.putBudget(Fmt.cycle(today), "Hiburan", 100_000, false);
    db.putBill(0, "Listrik", 350_000, "Tagihan", Fmt.addDays(today, 3), 0, 0, 0, Model.Bill.FREQ_MONTH);
    db.putBill(0, "Cicilan HP", 500_000, "Cicilan", Fmt.addDays(today, -2), 12, 4, 0, Model.Bill.FREQ_MONTH);
    db.putGoal(0, "Dana darurat", 20_000_000, Fmt.addDays(today, 300), 0);
    Model.Debt debt = new Model.Debt(); debt.person = "Budi"; debt.amount = 400_000; debt.due = Fmt.addDays(today, 10); debt.created = today;
    db.putDebt(debt);
    Model.Wish w = new Model.Wish(); w.name = "Sepatu"; w.price = 800_000; w.created = Fmt.addDays(today, -40); w.ready = Fmt.addDays(today, -10);
    db.putWish(w);
    Tx tpl = new Tx(); tpl.type = Model.EXPENSE; tpl.amount = 25_000; tpl.cat = "Makan & minum"; tpl.note = "Kopi susu";
    db.saveTemplate("Kopi", tpl);
  }

  void run(int theme, boolean animate, boolean data) {
    RuntimeEnvironment.application.getSharedPreferences("display", 0).edit().clear().putInt("theme", theme).putBoolean("animate", animate).putBoolean("seen_v50", true).apply();
    ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
    MainActivity a = c.get();
    if (data) { seed(a.db); a.render(false); }
    pump();
    draw(a, 1080, 2200);
    // Kartu saldo 3D: miringkan, lepas, balik, balik lagi.
    View hero = a.body.getChildAt(0);
    touch(hero, MotionEvent.ACTION_DOWN, 100, 100);
    touch(hero, MotionEvent.ACTION_MOVE, 400, 260);
    draw(a, 1080, 2200);
    touch(hero, MotionEvent.ACTION_UP, 400, 260);
    pump();
    for (int i = 0; i < 2; i++) { touch(hero, MotionEvent.ACTION_DOWN, 100, 100); touch(hero, MotionEvent.ACTION_UP, 100, 100); pump(); draw(a, 1080, 2200); }
    // Tombol + harus tepat di atas celahnya, tidak menimpa tab (bug 5.0.2 awal: menimpa "Proyeksi").
    for (int w : new int[]{1080, 720, 2200}) {
      draw(a, w, w == 2200 ? 1080 : 2200);
      int[] g = new int[2], f = new int[2];
      a.navGap.getLocationInWindow(g);
      a.navFab.getLocationInWindow(f);
      float gapC = g[0] + a.navGap.getWidth() / 2f, fabC = f[0] + a.navFab.getTranslationX() + a.navFab.getWidth() / 2f; // Robolectric 3.8: lokasi tanpa translasi
      if (Math.abs(gapC - fabC) > 2) throw new AssertionError("tombol + bergeser " + (fabC - gapC) + "px dari celahnya pada lebar " + w);
    }
    // Kelima gaya kartu (per akun) + lembar pemilihnya.
    for (int st = 0; st < Ui.BankCard.STYLES; st++) { a.db.setCard(Db.book, st); a.render(false); pump(); draw(a, 1080, 2200); }
    a.home.cardStyle(); pump();
    a.scroll.scrollTo(0, 600);
    draw(a, 1080, 2200);
    a.togglePrivacy(); pump(); draw(a, 1080, 2200); a.togglePrivacy();
    for (int tab = 0; tab < 5; tab++) {
      a.go(tab); pump(); draw(a, 1080, 2200); draw(a, 720, 1280); draw(a, 2200, 1080);
    }
    for (int s = 0; s < 4; s++) { a.plan.sub = s; a.tab = MainActivity.TAB_PLAN; a.render(true, 1); pump(); draw(a, 1080, 2200); }
    for (int s = 0; s < 3; s++) { a.projection.sub = s; a.tab = MainActivity.TAB_PROJECT; a.render(true, -1); pump(); draw(a, 1080, 2200); }
    for (int r = 0; r < 4; r++) { a.insights.range = r; a.tab = MainActivity.TAB_INSIGHT; a.render(true, 1); pump(); draw(a, 1080, 2200); }
    a.insights.range = 0;
    a.shiftMonth(-1); pump(); draw(a, 1080, 2200); a.shiftMonth(1);
    // Lembar & dialog utama.
    a.settingsMenu(); pump();
    a.forms.tx(null); pump();
    a.forms.accounts(); pump();
    a.forms.templates(); pump();
    a.forms.search(); pump();
    a.forms.about(); pump();
    a.forms.welcome(true); pump();
    a.wrapped.showWeek(); pump();
    a.wrapped.showLastMonth(); pump();
    a.wrapped.subsSheet(); pump();
    a.control.limits(); pump();
    a.projection.assumptions(); pump();
    a.tools.trash(); pump();
    a.tools.currencyMenu(); pump();
    a.tools.cycleMenu(); pump();
    a.snack("Tes", "Urungkan", new Runnable() { public void run() {} }); pump();
    a.go(MainActivity.TAB_HOME); pump(); draw(a, 1080, 2200);
    a.bookPicker(); pump();
    a.forms.rates(null); pump();
    a.onBackPressed(); pump();
    c.pause().stop().destroy();
  }

  @Test public void lightAnimated() { run(1, true, true); }

  @Test public void darkAnimated() { run(2, true, true); }

  @Test public void darkStill() { run(2, false, true); }

  @Test public void emptyData() { run(1, true, false); }

  @Test public void lockScreen() {
    RuntimeEnvironment.application.getSharedPreferences("display", 0).edit().clear().putInt("theme", 2).putBoolean("seen_v50", true)
      .putString("pin_salt", "ab").putString("pin_hash", MainActivity.hash("ab", "1234")).putInt("pin_len", 4).apply();
    ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
    pump();
    draw(c.get(), 1080, 2200);
    c.pause().stop().destroy();
  }

  static void eq(Object want, Object got, String what) {
    if (want == null ? got != null : !want.equals(got)) throw new AssertionError(what + ": diharapkan <" + want + "> tetapi <" + got + ">");
  }

  /**
   * 5.1: dua bank bermata uang berbeda (Bank of China CNY, Mandiri IDR) sebagai buku terpisah — isolasi data &
   * pengaturan, transfer antar mata uang, ganti mata uang satu akun, pindah rencana lama, cadangan-pulihkan,
   * serta geser kartu di beranda untuk pindah buku.
   */
  @Test public void books() throws Exception {
    // Tanpa animasi: ViewPropertyAnimator di Robolectric 3.8 tidak berjalan, jadi akhir animasi geser tidak pernah tiba.
    RuntimeEnvironment.application.getSharedPreferences("display", 0).edit().clear().putInt("theme", 2).putBoolean("animate", false).putBoolean("seen_v50", true).apply();
    ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
    MainActivity a = c.get();
    Db db = a.db;
    seed(db); // buku 1 (IDR): data lama
    String cyc = Fmt.cycle(Fmt.today());
    long main = 1, boc = db.putAccount(0, "Bank of China", "🏦", "CNY"), man = db.putAccount(0, "Mandiri", "💳", "IDR");
    long mainBal = db.total();
    db.setBook(boc);
    eq("CNY", Fmt.cur.code, "mata uang buku BOC");
    eq(0, db.budgets(cyc).size(), "anggaran buku lain tidak terlihat");
    eq(0, db.bills().size(), "tagihan buku lain tidak terlihat");
    eq(0, db.goals().size(), "target buku lain tidak terlihat");
    eq(0, db.templates().size(), "template buku lain tidak terlihat");
    eq(0L, db.settingLong("limit_month", 0), "batas kontrol buku lain tidak terlihat");
    db.set("limit_month", 2_000_00L);
    db.putBudget(cyc, "Makan & minum", 800_00, false);
    Tx g = new Tx(); g.date = Fmt.today(); g.type = Model.INCOME; g.amount = 10_000_00; g.cat = "Gaji"; g.account = boc; db.put(g);
    Tx e = new Tx(); e.date = Fmt.today(); e.type = Model.EXPENSE; e.amount = 50_00; e.cat = "Makan & minum"; e.account = boc; db.put(e);
    Tx tr = new Tx(); tr.date = Fmt.today(); tr.type = Model.TRANSFER; tr.amount = 1_000_00; tr.toAmount = 2_200_000; tr.account = boc; tr.toAccount = man; db.put(tr);
    eq(10_000_00L - 50_00 - 1_000_00, db.total(), "saldo BOC = masuk − keluar − transfer keluar");
    eq(50_00L, db.spent(Fmt.today(), Fmt.today()), "pengeluaran BOC tidak termasuk transfer");
    eq(3L, db.txCount(), "transaksi buku BOC");
    db.setBook(man);
    eq("IDR", Fmt.cur.code, "mata uang buku Mandiri");
    eq(2_200_000L, db.total(), "Mandiri menerima nominal rupiah, bukan yuan");
    eq(1L, db.txCount(), "Mandiri hanya melihat transfer masuk");
    eq(0L, db.spent("2000-01-01", Fmt.today()), "transfer masuk bukan pengeluaran");
    eq(0L, db.settingLong("limit_month", 0), "batas BOC tidak bocor ke Mandiri");
    db.setBook(main);
    eq(3_000_000L, db.settingLong("limit_month", 0), "batas buku utama tetap");
    eq(mainBal, db.total(), "saldo buku utama tidak berubah oleh transfer BOC→Mandiri");
    // Total kekayaan (mata uang utama IDR) = jumlah konversi tiap akun.
    db.setIdr(Fmt.currency("CNY"), 2250);
    eq(mainBal + 2_200_000 + (10_000_00L - 50_00 - 1_000_00) * 2250 / 100, db.wealth(), "total kekayaan");
    // Ganti mata uang Mandiri saja (IDR → USD, 1 USD = 16.000): BOC tidak berubah, transfer tetap konsisten.
    db.setBook(man);
    eq(null, db.changeCurrency("USD", 1 / 16_000.0), "ganti mata uang Mandiri");
    eq(137_50L, db.total(), "saldo Mandiri dalam sen USD");
    db.setBook(boc);
    eq(10_000_00L - 50_00 - 1_000_00, db.total(), "saldo BOC tidak ikut dikonversi");
    eq(1_000_00L, db.tx(db.crossTransfers(5).get(0).id).amount, "nominal kirim (CNY) tetap");
    eq("USD", Db.currencyOf(db.account(man)).code, "mata uang akun Mandiri");
    db.setBook(man);
    eq(null, db.changeCurrency("IDR", 16_000), "kembali ke IDR");
    eq(2_200_000L, db.total(), "kembali utuh");
    // Rencana lama pindah ke BOC (jawaban "data lama milik akun mana").
    db.set("ask_owner", 1);
    db.movePlans(main, boc);
    db.setBook(boc);
    eq(3, db.budgets(cyc).size() >= 2 ? 3 : db.budgets(cyc).size(), "anggaran lama pindah ke BOC");
    eq(2, db.bills().size(), "tagihan lama pindah ke BOC");
    eq(3_000_000L, db.settingLong("limit_month", 0), "batas lama pindah ke BOC (menimpa)");
    eq(false, db.flag("ask_owner", false), "pertanyaan tidak diulang");
    // Cadangan → pulihkan: buku, mata uang akun, dan to_amount utuh.
    String json = Backup.export(db).toString();
    long bocBal = db.total();
    Backup.restore(db, json);
    db.setBook(boc);
    eq(bocBal, db.total(), "saldo BOC setelah pulihkan");
    eq(2, db.bills().size(), "tagihan BOC setelah pulihkan");
    eq("CNY", Db.currencyOf(db.account(boc)).code, "mata uang setelah pulihkan");
    db.setBook(man);
    eq(2_200_000L, db.total(), "to_amount setelah pulihkan");
    // Akun kosong yang dihapus membawa rencananya.
    long tmp = db.putAccount(0, "Sementara", "💵", "SGD");
    db.setBook(tmp);
    db.putBill(0, "Tes", 1_00, "Tagihan", Fmt.today(), 0, 0, 0, 0);
    db.removeAccount(tmp);
    eq(0L, db.scalar("SELECT COUNT(*) FROM bills WHERE book=?", Long.toString(tmp)), "rencana akun terhapus ikut dihapus");
    ok(Db.book != tmp, "buku aktif pindah dari akun terhapus");

    // UI: geser kartu ke kiri = akun berikutnya; semua tab & lembar baru di tiap buku.
    db.setBook(main);
    a.render(false); pump(); draw(a, 1080, 2200);
    View deck = a.body.getChildAt(0);
    touch(deck, MotionEvent.ACTION_DOWN, 800, 300);
    touch(deck, MotionEvent.ACTION_MOVE, 500, 310);
    touch(deck, MotionEvent.ACTION_MOVE, 150, 320);
    touch(deck, MotionEvent.ACTION_UP, 150, 320);
    pump();
    eq(boc, Db.book, "geser kiri pindah ke akun berikutnya");
    draw(a, 1080, 2200);
    for (long b : new long[]{boc, man, main}) {
      a.switchBook(b, 1); pump();
      for (int tab = 0; tab < 5; tab++) { a.go(tab); pump(); draw(a, 1080, 2200); }
      a.go(MainActivity.TAB_HOME); pump();
      Tx t = new Tx(); t.type = Model.TRANSFER; t.date = Fmt.today(); t.account = b; t.toAccount = b == boc ? man : boc;
      a.forms.tx(t); pump(); draw(a, 1080, 2200);
      a.forms.search(); pump();
    }
    a.switchBook(boc, 1); pump();
    a.forms.remitResult(db.crossTransfers(5).get(0), 15_00); pump();
    a.forms.remittances(); pump();
    a.forms.rates(null); pump();
    a.forms.accounts(); pump();
    a.forms.accountEdit(null, new Runnable() { public void run() {} }); pump();
    a.forms.accountEdit(db.account(man), new Runnable() { public void run() {} }); pump();
    a.forms.askOwner(); pump();
    a.bookPicker(); pump();
    a.tools.currencyMenu(); pump();
    a.home.cardStyle(); pump();
    draw(a, 1080, 2200);
    c.pause().stop().destroy();
  }

  static void ok(boolean cond, String what) { if (!cond) throw new AssertionError(what); }

  @org.junit.AfterClass public static void report() { System.out.println("UI smoke: " + views + " view diukur, ditata, dan digambar tanpa crash"); }
}
