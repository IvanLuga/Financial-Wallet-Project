package id.ivan.dompet;

/**
 * Buku per akun & kurs (5.1), tanpa dependensi Android agar bisa diuji di JVM.
 * Setiap akun adalah satu buku: transaksi, laporan, rencana, dan pengaturan nominalnya terpisah.
 */
final class Books {
  private Books() {}

  /** Pengaturan milik buku (nominal & asumsi per akun). Sisanya (nama, siklus, notifikasi, kurs) berlaku global. */
  static final String[] KEYS = {"limit_month", "limit_week", "limit_day", "unusual_min", "safe_buffer", "nospend_target", "fi_multiple", "hemat", "pace_personal"};
  static final String[] PREFIXES = {"sim_", "asm_", "sub_"};

  static boolean scoped(String key) {
    for (String k : KEYS) if (k.equals(key)) return true;
    for (String p : PREFIXES) if (key.startsWith(p)) return true;
    return false;
  }

  /** Awalan kunci pengaturan buku, mis. "b2_". Huruf kecil, angka, garis bawah (lolos validasi cadangan). */
  static String prefix(long book) { return "b" + book + "_"; }

  static String key(long book, String key) { return scoped(key) ? prefix(book) + key : key; }

  /** Kunci pengaturan kurs: nilai 1 unit mata uang dalam rupiah (sama seperti Currency.ref). */
  static String rateKey(String code) { return "rate_" + code.toLowerCase(java.util.Locale.ROOT); }

  /** Kurs dari rupiah per unit: 1 unit `from` = hasil unit `to`. */
  static double rate(double idrFrom, double idrTo) { return idrFrom / idrTo; }

  /** Konversi nominal satuan terkecil antar mata uang memakai nilai rupiah per unit; dibatasi agar tidak meluap. */
  static long convert(long minor, Fmt.Currency from, double idrFrom, Fmt.Currency to, double idrTo) {
    if (from.code.equals(to.code)) return minor;
    long r = Fmt.convert(minor, from.dec, to.dec, rate(idrFrom, idrTo), Fmt.MAX_AMOUNT * 1000);
    return r == Fmt.OVERFLOW ? (minor < 0 ? -Fmt.MAX_AMOUNT * 1000 : Fmt.MAX_AMOUNT * 1000) : r;
  }

  /** Kurs efektif transfer: berapa unit `to` yang diterima per 1 unit `from` yang dikirim. */
  static double effective(long sent, Fmt.Currency from, long received, Fmt.Currency to) {
    if (sent <= 0 || received <= 0) return 0;
    return ((double) received / Fmt.pow10(to.dec)) / ((double) sent / Fmt.pow10(from.dec));
  }

  /**
   * Selisih kurs sebuah kiriman dibanding kurs acuan, dalam satuan terkecil mata uang tujuan:
   * positif = menerima lebih sedikit dari seharusnya (rugi), negatif = untung.
   */
  static long spread(long sent, Fmt.Currency from, long received, Fmt.Currency to, double refRate) {
    long fair = Fmt.convert(sent, from.dec, to.dec, refRate, Fmt.MAX_AMOUNT * 1000);
    return fair == Fmt.OVERFLOW ? 0 : fair - received;
  }

  /**
   * Teks kurs "1 CNY = Rp2.250" dengan mata uang bernilai lebih besar di kiri (agar angkanya tidak 0,000…).
   * idrA/idrB = nilai rupiah per unit.
   */
  static String pair(Fmt.Currency a, double idrA, Fmt.Currency b, double idrB) {
    boolean aBig = idrA >= idrB;
    Fmt.Currency big = aBig ? a : b, small = aBig ? b : a;
    double r = aBig ? idrA / idrB : idrB / idrA;
    return "1 " + big.code + " = " + small.symbol + decimal(r);
  }

  /** Angka kurs ringkas: 4 angka penting di belakang koma bila kecil, gaya Indonesia. */
  static String decimal(double v) {
    if (!(v > 0) || Double.isInfinite(v)) return "0";
    int digits = v >= 1000 ? 0 : v >= 100 ? 1 : v >= 1 ? 2 : Math.min(8, 3 - (int) Math.floor(Math.log10(v)));
    java.text.DecimalFormatSymbols sy = new java.text.DecimalFormatSymbols(java.util.Locale.ROOT);
    sy.setDecimalSeparator(','); sy.setGroupingSeparator('.');
    StringBuilder pat = new StringBuilder("#,##0");
    if (digits > 0) { pat.append('.'); for (int i = 0; i < digits; i++) pat.append('#'); }
    return new java.text.DecimalFormat(pat.toString(), sy).format(v);
  }

  static final String OUT = "Transfer keluar", IN = "Transfer masuk";

  /**
   * Transaksi buku dilihat sebagai arus kas akun itu (untuk prediksi saldo): transfer keluar = pengeluaran, transfer
   * masuk = pemasukan sebesar nominal yang diterima. Laporan & anggaran tetap memakai transaksi asli (transfer
   * tidak dihitung). Daftar asli tidak diubah.
   */
  static java.util.ArrayList<Model.Tx> flows(java.util.List<Model.Tx> list, long book, java.util.Map<Long, String> names) {
    java.util.ArrayList<Model.Tx> out = new java.util.ArrayList<>(list.size());
    for (Model.Tx t : list) {
      if (t.type != Model.TRANSFER) { out.add(t); continue; }
      boolean in = t.toAccount == book && t.account != book;
      if (!in && t.account != book) continue;
      Model.Tx x = t.copy();
      x.type = in ? Model.INCOME : Model.EXPENSE;
      x.amount = in ? Model.received(t) : t.amount;
      x.cat = in ? IN : OUT;
      String other = names == null ? null : names.get(in ? t.account : t.toAccount);
      x.note = (in ? "dari " : "ke ") + (other == null ? "akun lain" : other);
      x.toAccount = 0;
      x.toAmount = 0;
      out.add(x);
    }
    return out;
  }

  /** Membaca angka kurs yang diketik ("2.250", "2250,5", "0,00044"); NaN bila tidak valid. */
  static double parseRate(String s) {
    if (s == null) return Double.NaN;
    String t = s.trim().replace(" ", "");
    if (t.isEmpty()) return Double.NaN;
    if (t.indexOf(',') >= 0) t = t.replace(".", "").replace(',', '.');
    else if (t.indexOf('.') >= 0 && t.indexOf('.') == t.lastIndexOf('.') && t.length() - t.indexOf('.') - 1 != 3) { /* "2250.5": titik desimal */ }
    else t = t.replace(".", "");
    try {
      double v = Double.parseDouble(t);
      return v > 0 && !Double.isInfinite(v) ? v : Double.NaN;
    } catch (NumberFormatException e) { return Double.NaN; }
  }
}
