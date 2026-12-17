package id.ivan.dompet;

import id.ivan.dompet.Model.Tx;
import java.util.ArrayList;
import java.util.HashMap;

/** Uji buku per akun & kurs 5.1. Jalankan: bash tests/run_logic_tests.sh */
public class V510Test {
  static int passed = 0;

  static void eq(Object expected, Object actual, String what) {
    if (expected == null ? actual != null : !expected.equals(actual))
      throw new AssertionError(what + ": diharapkan <" + expected + "> tetapi <" + actual + ">");
    passed++;
  }

  static void ok(boolean cond, String what) { if (!cond) throw new AssertionError(what); passed++; }

  static Tx tx(int type, long amount, long account, long to, long toAmount) {
    Tx t = new Tx();
    t.date = "2026-12-01"; t.type = type; t.amount = amount; t.cat = type == Model.TRANSFER ? Model.TRANSFER_CAT : "Gaji"; t.note = "";
    t.account = account; t.toAccount = to; t.toAmount = toAmount;
    return t;
  }

  public static void main(String[] args) {
    Fmt.Currency idr = Fmt.currency("IDR"), cny = Fmt.currency("CNY"), usd = Fmt.currency("USD"), jpy = Fmt.currency("JPY");

    // 1. Pengaturan milik buku vs global.
    ok(Books.scoped("limit_month") && Books.scoped("sim_s1e") && Books.scoped("asm_inc") && Books.scoped("sub_00ab12cd"), "kunci nominal milik buku");
    ok(!Books.scoped("name") && !Books.scoped("cycle_day") && !Books.scoped("currency") && !Books.scoped("book") && !Books.scoped("n_bills") && !Books.scoped("rate_cny"), "kunci global");
    eq("b2_limit_month", Books.key(2, "limit_month"), "kunci buku 2");
    eq("name", Books.key(2, "name"), "kunci global tidak berawalan");
    ok(Books.key(12, "sim_s3e").matches("[a-z0-9_]{1,40}"), "kunci buku lolos validasi cadangan");
    ok(Books.rateKey("CNY").matches("[a-z0-9_]{1,40}"), "kunci kurs lolos validasi cadangan");

    // 2. Konversi: 1 CNY = Rp2.250 (nilai rupiah per unit).
    eq(225_000L, Books.convert(100_00, cny, 2250, idr, 1), "CN¥100,00 -> Rp225.000");
    eq(44_44L, Books.convert(100_000, idr, 1, cny, 2250), "Rp100.000 -> CN¥44,44");
    eq(5_000L, Books.convert(5_000, cny, 2250, cny, 2250), "mata uang sama tidak berubah");
    eq(-225_000L, Books.convert(-100_00, cny, 2250, idr, 1), "saldo negatif ikut dikonversi");
    ok(Books.convert(Fmt.MAX_AMOUNT, idr, 1, jpy, 0.0001) > 0, "konversi ekstrem tidak meluap ke negatif");

    // 3. Kurs efektif & selisih kiriman: kirim CN¥1.000,00, terima Rp2.200.000 (kurs acuan 2.250).
    double eff = Books.effective(1_000_00, cny, 2_200_000, idr);
    ok(Math.abs(eff - 2200) < 1e-9, "kurs efektif 1 CNY = Rp2.200");
    eq(50_000L, Books.spread(1_000_00, cny, 2_200_000, idr, 2250), "rugi selisih kurs Rp50.000");
    eq(-50_000L, Books.spread(1_000_00, cny, 2_300_000, idr, 2250), "untung bila diterima lebih");
    ok(Books.effective(0, cny, 1, idr) == 0, "kirim 0 tidak membagi nol");
    double back = Books.effective(2_200_000, idr, 977_78, cny);
    ok(Math.abs(back - 977.78 / 2_200_000) < 1e-12, "kurs efektif arah sebaliknya");

    // 4. Teks kurs: mata uang bernilai besar di kiri.
    eq("1 CNY = Rp2.250", Books.pair(cny, 2250, idr, 1), "pasangan CNY/IDR");
    eq("1 CNY = Rp2.250", Books.pair(idr, 1, cny, 2250), "urutan masukan tidak penting");
    eq("1 USD = CN¥7,24", Books.pair(usd, 16_300, cny, 2250), "pasangan USD/CNY");
    eq("1 JPY = Rp108", Books.pair(jpy, 108, idr, 1), "pasangan JPY/IDR");
    eq("0,0004444", Books.decimal(1 / 2250.0), "angka kecil tetap terbaca");

    // 5. Membaca kurs yang diketik.
    ok(Math.abs(Books.parseRate("2.250") - 2250) < 1e-9, "titik ribuan");
    ok(Math.abs(Books.parseRate("2250,5") - 2250.5) < 1e-9, "koma desimal");
    ok(Math.abs(Books.parseRate("2.250,75") - 2250.75) < 1e-9, "ribuan + desimal");
    ok(Math.abs(Books.parseRate("0,00044") - 0.00044) < 1e-12, "kurs kecil");
    ok(Math.abs(Books.parseRate("7.24") - 7.24) < 1e-9, "titik desimal 2 angka");
    ok(Double.isNaN(Books.parseRate("")) && Double.isNaN(Books.parseRate("0")) && Double.isNaN(Books.parseRate("abc")), "kurs tidak valid");

    // 6. Transfer sebagai arus kas buku (prediksi): keluar = pengeluaran, masuk = nominal diterima.
    HashMap<Long, String> names = new HashMap<>();
    names.put(1L, "Bank of China"); names.put(2L, "Mandiri"); names.put(3L, "Tunai");
    ArrayList<Tx> l = new ArrayList<>();
    l.add(tx(Model.INCOME, 5_000_00, 1, 0, 0));
    l.add(tx(Model.TRANSFER, 1_000_00, 1, 2, 2_200_000)); // BOC -> Mandiri (CNY -> IDR)
    l.add(tx(Model.TRANSFER, 50_000, 2, 3, 0));           // Mandiri -> Tunai (buku lain)
    ArrayList<Tx> boc = Books.flows(l, 1, names);
    eq(2, boc.size(), "transfer yang tidak menyentuh buku dibuang");
    eq(Model.EXPENSE, boc.get(1).type, "transfer keluar = pengeluaran");
    eq(1_000_00L, boc.get(1).amount, "nominal dikirim");
    eq(Books.OUT, boc.get(1).cat, "kategori transfer keluar");
    eq("ke Mandiri", boc.get(1).note, "catatan tujuan");
    // Masukan flows() sudah dibatasi buku oleh Db (db.range): Mandiri hanya melihat kedua transfer.
    ArrayList<Tx> man = Books.flows(l.subList(1, 3), 2, names);
    eq(2, man.size(), "Mandiri: masuk dari BOC & keluar ke Tunai");
    eq(Model.INCOME, man.get(0).type, "transfer masuk = pemasukan");
    eq(2_200_000L, man.get(0).amount, "nominal yang diterima, bukan yang dikirim");
    eq("dari Bank of China", man.get(0).note, "catatan sumber");
    eq(Model.EXPENSE, man.get(1).type, "Mandiri -> Tunai keluar");
    eq(Model.TRANSFER, l.get(1).type, "daftar asli tidak diubah");
    ok(Forecast.flow(man.get(0)) && Forecast.flow(boc.get(1)), "dihitung arus kas oleh prediksi");
    eq(2_200_000L, Model.received(l.get(1)), "received() memakai to_amount");
    eq(50_000L, Model.received(l.get(2)), "received() sama mata uang = amount");

    // 7. Format nominal mata uang lain tanpa mengubah mata uang aktif.
    Fmt.setCurrency("IDR");
    eq("CN¥1.234,50", Fmt.rp(1_234_50, cny), "format CNY saat buku IDR");
    eq("IDR", Fmt.cur.code, "mata uang aktif kembali");
    eq(1_234_50L, Fmt.parseAmount("1.234,50", cny), "parse CNY saat buku IDR");
    eq(1_234L, Fmt.parseAmount("1.234", idr), "parse IDR");
    eq("IDR", Fmt.cur.code, "parse tidak mengubah mata uang aktif");

    System.out.println("PASS " + passed + " pemeriksaan 5.1 (buku per akun, kunci pengaturan, kurs, kiriman antar mata uang, arus kas transfer)");
  }
}
