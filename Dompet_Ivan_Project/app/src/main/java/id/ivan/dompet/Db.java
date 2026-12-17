package id.ivan.dompet;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import id.ivan.dompet.Model.Account;
import id.ivan.dompet.Model.Bill;
import id.ivan.dompet.Model.Budget;
import id.ivan.dompet.Model.Category;
import id.ivan.dompet.Model.Debt;
import id.ivan.dompet.Model.Goal;
import id.ivan.dompet.Model.Template;
import id.ivan.dompet.Model.Tx;
import id.ivan.dompet.Model.Wish;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;

/** Database lokal (SQLite). Nama berkas tetap "dompet.db" agar data v1–3.5 ikut termigrasi. */
final class Db extends SQLiteOpenHelper {
  private final HashMap<String, String> iconCache = new HashMap<>();

  Db(Context c) { super(c.getApplicationContext(), "dompet.db", null, Schema.DB_VERSION); }

  @Override public void onCreate(SQLiteDatabase d) {
    exec(d, Schema.V1);
    exec(d, Schema.V2);
    upgradeTo3(d);
    upgradeTo4(d);
    exec(d, Schema.V5);
    exec(d, Schema.V6);
    exec(d, Schema.V7);
    adoptLegacy(d);
  }

  @Override public void onUpgrade(SQLiteDatabase d, int old, int now) {
    if (old < 2) exec(d, Schema.V2);
    if (old < 3) upgradeTo3(d);
    if (old < 4) upgradeTo4(d);
    if (old < 5) exec(d, Schema.V5);
    if (old < 6) exec(d, Schema.V6);
    if (old < 7) { exec(d, Schema.V7); adoptLegacy(d); }
  }

  /**
   * Mata uang dan awal siklus keuangan dibaca setiap kali database dibuka (juga dari alarm, widget, dan
   * pembaca notifikasi di latar belakang).
   */
  @Override public void onOpen(SQLiteDatabase d) { applySettings(d); }

  /**
   * Buku aktif (5.1): id akun yang sedang dilihat. Semua query transaksi, rencana, dan pengaturan nominal dibatasi
   * ke buku ini, dan Fmt.cur = mata uang akun ini. Statis seperti Fmt.cur (satu proses = satu buku aktif).
   */
  static long book = 1;

  private static String str(SQLiteDatabase d, String key, String def) {
    Cursor c = d.rawQuery("SELECT value FROM settings WHERE key=?", new String[]{key});
    try { return c.moveToFirst() ? c.getString(0) : def; } finally { c.close(); }
  }

  static void applySettings(SQLiteDatabase d) {
    Fmt.base = Fmt.currency(str(d, "currency", "IDR"));
    long want = 1;
    try { want = Long.parseLong(str(d, "book", "1")); } catch (NumberFormatException ignored) {}
    // Buku yang diminta bila masih aktif; bila tidak (dihapus/diarsipkan), akun aktif pertama.
    Cursor c = d.rawQuery("SELECT id,currency FROM accounts WHERE archived=0 ORDER BY id=? DESC,id LIMIT 1", new String[]{Long.toString(want)});
    try {
      if (c.moveToFirst()) { book = c.getLong(0); Fmt.setCurrency(c.getString(1).isEmpty() ? Fmt.base.code : c.getString(1)); }
      else { book = 1; Fmt.cur = Fmt.base; }
    } finally { c.close(); }
    c = d.rawQuery("SELECT value FROM settings WHERE key='cycle_day'", null);
    int day = 1;
    try { if (c.moveToFirst()) day = Integer.parseInt(c.getString(0)); } catch (NumberFormatException ignored) {} finally { c.close(); }
    Fmt.setCycleDay(day);
  }

  /** Dipanggil setelah data diganti seluruhnya (pulihkan/reset) atau pengaturan siklus berubah. */
  void reloaded() { iconCache.clear(); applySettings(getReadableDatabase()); }

  private static void exec(SQLiteDatabase d, String[] sql) { for (String s : sql) d.execSQL(s); }

  /**
   * 5.1: data dari versi bermata uang tunggal. Akun tanpa mata uang memakai mata uang lama; pengaturan nominal
   * (batas kontrol, simulasi, …) dipindah ke buku akun utama. Bila ada lebih dari satu akun dan ada rencana lama,
   * pengguna ditanya sekali milik akun mana (MainActivity, kunci "ask_owner"). Aman dipanggil berulang.
   */
  static void adoptLegacy(SQLiteDatabase d) {
    d.execSQL("UPDATE accounts SET currency=? WHERE currency=''", new Object[]{str(d, "currency", "IDR")});
    ArrayList<String> keys = new ArrayList<>();
    Cursor c = d.rawQuery("SELECT key FROM settings", null);
    try { while (c.moveToNext()) if (Books.scoped(c.getString(0))) keys.add(c.getString(0)); } finally { c.close(); }
    for (String k : keys) {
      d.execSQL("INSERT OR IGNORE INTO settings(key,value) SELECT ?,value FROM settings WHERE key=?", new Object[]{Books.prefix(1) + k, k});
      d.delete("settings", "key=?", new String[]{k});
    }
    long accounts = DatabaseUtils.longForQuery(d, "SELECT COUNT(*) FROM accounts WHERE archived=0", null);
    long plans = DatabaseUtils.longForQuery(d, "SELECT (SELECT COUNT(*) FROM budgets)+(SELECT COUNT(*) FROM bills)+(SELECT COUNT(*) FROM goals)+(SELECT COUNT(*) FROM debts)+(SELECT COUNT(*) FROM wishes)", null);
    if (accounts > 1 && (plans > 0 || !keys.isEmpty())) d.execSQL("INSERT OR REPLACE INTO settings(key,value) VALUES('ask_owner','1')");
  }

  private void upgradeTo3(SQLiteDatabase d) { exec(d, Schema.V3); seedCategories(d); }

  private void upgradeTo4(SQLiteDatabase d) { exec(d, Schema.V4); seedCategories(d); seedIcons(d); }

  static void seedCategories(SQLiteDatabase d) {
    for (String n : Schema.EXP) insertCategory(d, 0, n, "");
    for (String n : Schema.INC) insertCategory(d, 1, n, "");
    Cursor c = d.rawQuery("SELECT DISTINCT type,category FROM tx WHERE type IN (0,1) UNION SELECT type,category FROM templates WHERE type IN (0,1)", null);
    try { while (c.moveToNext()) insertCategory(d, c.getInt(0), c.getString(1), ""); } finally { c.close(); }
    c = d.rawQuery("SELECT DISTINCT category FROM budgets", null);
    try { while (c.moveToNext()) insertCategory(d, 0, c.getString(0), ""); } finally { c.close(); }
  }

  static void seedIcons(SQLiteDatabase d) {
    for (String[] p : Schema.DEFAULT_ICONS) d.execSQL("UPDATE categories SET icon=? WHERE name=? AND icon=''", new Object[]{p[1], p[0]});
    d.execSQL("UPDATE categories SET icon='💰' WHERE type=1 AND name='Lainnya' AND icon=''");
    d.execSQL("UPDATE categories SET icon='📦' WHERE type=0 AND name='Lainnya' AND icon=''");
  }

  static void insertCategory(SQLiteDatabase d, int type, String name, String icon) {
    if (name == null || name.trim().isEmpty() || type < 0 || type > 1) return;
    ContentValues v = new ContentValues();
    v.put("type", type); v.put("name", name);
    // Kolom icon baru ada sejak skema 4; seedCategories() juga dipanggil saat migrasi ke skema 3.
    if (icon != null && !icon.isEmpty()) v.put("icon", icon);
    d.insertWithOnConflict("categories", null, v, SQLiteDatabase.CONFLICT_IGNORE);
  }

  private static String[] a(Object... o) {
    String[] s = new String[o.length];
    for (int i = 0; i < o.length; i++) s[i] = String.valueOf(o[i]);
    return s;
  }

  long scalar(String sql, String... args) {
    Cursor c = getReadableDatabase().rawQuery(sql, args);
    try { return c.moveToFirst() && !c.isNull(0) ? c.getLong(0) : 0; } finally { c.close(); }
  }

  // ---------------- Kategori ----------------

  ArrayList<Category> categories(int type) {
    ArrayList<Category> out = new ArrayList<>();
    Cursor c = getReadableDatabase().query("categories", new String[]{"name", "icon"}, "type=?", a(type), null, null, "name COLLATE NOCASE");
    try {
      while (c.moveToNext()) {
        Category k = new Category();
        k.type = type; k.name = c.getString(0); k.icon = c.getString(1);
        out.add(k);
      }
    } finally { c.close(); }
    return out;
  }

  ArrayList<String> categoryNames(int type) {
    ArrayList<String> out = new ArrayList<>();
    for (Category k : categories(type)) out.add(k.name);
    return out;
  }

  /** Ikon kategori; transfer memakai ikon panah. Hasil kosong berarti tampilkan huruf awal. */
  String icon(int type, String name) {
    if (type == Model.TRANSFER) return "🔁";
    String key = type + "|" + name.toLowerCase();
    String v = iconCache.get(key);
    if (v != null) return v;
    Cursor c = getReadableDatabase().rawQuery("SELECT icon FROM categories WHERE type=? AND name=?", a(type, name));
    try { v = c.moveToFirst() ? c.getString(0) : ""; } finally { c.close(); }
    iconCache.put(key, v);
    return v;
  }

  boolean addCategory(int type, String name, String icon) {
    for (String n : categoryNames(type)) if (n.equalsIgnoreCase(name)) return false;
    insertCategory(getWritableDatabase(), type, name, icon);
    iconCache.clear();
    return true;
  }

  /** Mengganti nama kategori sekaligus semua transaksi, amplop, dan template yang memakainya. */
  boolean renameCategory(int type, String old, String name, String icon) {
    if (!old.equalsIgnoreCase(name)) for (String n : categoryNames(type)) if (n.equalsIgnoreCase(name)) return false;
    SQLiteDatabase d = getWritableDatabase();
    d.beginTransaction();
    try {
      ContentValues v = new ContentValues();
      v.put("name", name); v.put("icon", icon);
      d.update("categories", v, "type=? AND name=?", a(type, old));
      ContentValues t = new ContentValues();
      t.put("category", name);
      d.update("tx", t, "type=? AND category=?", a(type, old));
      d.update("templates", t, "type=? AND category=?", a(type, old));
      if (type == 0) {
        // Gabungkan jika amplop dengan nama baru sudah ada di periode yang sama.
        d.execSQL("DELETE FROM budgets WHERE category=? AND period IN (SELECT period FROM budgets WHERE category=?)", new Object[]{old, name});
        d.update("budgets", t, "category=?", a(old));
      }
      d.setTransactionSuccessful();
    } finally { d.endTransaction(); }
    iconCache.clear();
    return true;
  }

  /** Menghapus kategori; transaksi dan template dipindah ke kategori pengganti. */
  void deleteCategory(int type, String name, String replacement) {
    SQLiteDatabase d = getWritableDatabase();
    d.beginTransaction();
    try {
      ContentValues t = new ContentValues();
      t.put("category", replacement);
      d.update("tx", t, "type=? AND category=?", a(type, name));
      d.update("templates", t, "type=? AND category=?", a(type, name));
      if (type == 0) d.delete("budgets", "category=?", a(name));
      d.delete("categories", "type=? AND name=?", a(type, name));
      insertCategory(d, type, replacement, "");
      d.setTransactionSuccessful();
    } finally { d.endTransaction(); }
    iconCache.clear();
  }

  long categoryUsage(int type, String name) { return scalar("SELECT COUNT(*) FROM tx WHERE type=? AND category=?", a(type, name)); }

  // ---------------- Akun ----------------

  private ArrayList<Account> accCache;
  private String accStamp = "";

  /**
   * Penanda perubahan data: total_changes() berubah pada setiap tulis lewat koneksi ini, data_version berubah bila
   * koneksi lain (widget, alarm) menulis. Saldo akun hanya dihitung ulang bila salah satunya berubah (5.1).
   */
  private String stamp() {
    return scalar("SELECT total_changes()") + "/" + scalar("PRAGMA data_version");
  }

  /** Semua akun dengan saldo dalam mata uang masing-masing (di-cache; jangan mengubah objek hasilnya). */
  ArrayList<Account> accounts(boolean includeArchived) {
    String st = stamp();
    if (accCache == null || !st.equals(accStamp)) { accCache = loadAccounts(); accStamp = st; }
    if (includeArchived) return new ArrayList<>(accCache);
    ArrayList<Account> out = new ArrayList<>();
    for (Account x : accCache) if (!x.archived) out.add(x);
    return out;
  }

  private ArrayList<Account> loadAccounts() {
    HashMap<Long, Long> bal = new HashMap<>();
    Cursor c = getReadableDatabase().rawQuery("SELECT account,SUM(CASE type WHEN 1 THEN amount ELSE -amount END) FROM tx GROUP BY account", null);
    try { while (c.moveToNext()) bal.put(c.getLong(0), c.getLong(1)); } finally { c.close(); }
    c = getReadableDatabase().rawQuery("SELECT to_account,SUM(CASE WHEN to_amount>0 THEN to_amount ELSE amount END) FROM tx WHERE type=2 GROUP BY to_account", null);
    try {
      while (c.moveToNext()) {
        Long old = bal.get(c.getLong(0));
        bal.put(c.getLong(0), (old == null ? 0 : old) + c.getLong(1));
      }
    } finally { c.close(); }
    ArrayList<Account> out = new ArrayList<>();
    c = getReadableDatabase().query("accounts", new String[]{"id", "name", "icon", "color", "archived", "currency", "card"}, null, null, null, null, "id");
    try {
      while (c.moveToNext()) {
        Account x = new Account();
        x.id = c.getLong(0); x.name = c.getString(1); x.icon = c.getString(2); x.color = c.getInt(3); x.archived = c.getInt(4) != 0;
        x.currency = c.getString(5); x.card = c.getInt(6);
        Long b = bal.get(x.id);
        x.balance = b == null ? 0 : b;
        out.add(x);
      }
    } finally { c.close(); }
    return out;
  }

  Account account(long id) {
    for (Account x : accounts(true)) if (x.id == id) return x;
    return null;
  }

  String accountName(long id) { Account x = account(id); return x == null ? "Akun #" + id : x.name; }

  static Fmt.Currency currencyOf(Account x) { return x == null || x.currency.isEmpty() ? Fmt.base : Fmt.currency(x.currency); }

  Fmt.Currency currencyOf(long id) { return currencyOf(account(id)); }

  Account bookAccount() { return account(book); }

  /** Pindah buku untuk sementara (tidak disimpan), mis. pengecekan latar belakang per akun. */
  void useBook(long id) {
    Account x = account(id);
    if (x == null) return;
    book = id;
    Fmt.setCurrency(currencyOf(x).code);
  }

  /** Pindah buku aktif dan mengingatnya. */
  void setBook(long id) { if (account(id) == null) return; set("book", id); useBook(id); }

  /** @param currency kode mata uang, hanya untuk akun baru (akun lama diganti lewat changeCurrency). */
  long putAccount(long id, String name, String icon, String currency) {
    ContentValues v = new ContentValues();
    v.put("name", name); v.put("icon", icon);
    if (id == 0) {
      v.put("currency", currency == null || currency.isEmpty() ? Fmt.base.code : currency);
      // Gaya kartu bergiliran agar akun baru langsung berbeda dari yang lain.
      v.put("card", (int) (scalar("SELECT COUNT(*) FROM accounts") % Ui.BankCard.STYLES));
      return getWritableDatabase().insertOrThrow("accounts", null, v);
    }
    getWritableDatabase().update("accounts", v, "id=?", a(id));
    return id;
  }

  void setCard(long id, int style) { ContentValues v = new ContentValues(); v.put("card", style); getWritableDatabase().update("accounts", v, "id=?", a(id)); }

  /** Tabel rencana milik buku (kolom book). Template memakai kolom account. */
  static final String[] PLAN_TABLES = {"budgets", "bills", "goals", "debts", "wishes"};

  /**
   * Akun tanpa transaksi dihapus beserta rencana & pengaturan bukunya; akun yang punya riwayat hanya diarsipkan
   * (rencananya tetap ada bila diaktifkan lagi). Akun utama tidak bisa dihapus.
   */
  boolean removeAccount(long id) {
    if (id == 1) return false;
    long used = scalar("SELECT COUNT(*) FROM tx WHERE account=? OR to_account=?", a(id, id));
    SQLiteDatabase d = getWritableDatabase();
    d.beginTransaction();
    try {
      if (used == 0) {
        d.delete("accounts", "id=?", a(id));
        d.delete("contributions", "goal_id IN (SELECT id FROM goals WHERE book=?)", a(id));
        for (String t : PLAN_TABLES) d.delete(t, "book=?", a(id));
        d.delete("templates", "account=?", a(id));
        d.delete("settings", "key GLOB ?", a(Books.prefix(id) + "*"));
        d.execSQL("UPDATE goals SET account=0 WHERE account=?", new Object[]{id});
      } else { ContentValues v = new ContentValues(); v.put("archived", 1); d.update("accounts", v, "id=?", a(id)); }
      d.setTransactionSuccessful();
    } finally { d.endTransaction(); }
    if (book == id) reloaded();
    return true;
  }

  /** Memindahkan seluruh rencana & pengaturan buku `from` ke buku `to` (jawaban pertanyaan "data lama milik akun mana"). */
  void movePlans(long from, long to) {
    SQLiteDatabase d = getWritableDatabase();
    d.beginTransaction();
    try {
      if (from != to) {
        ContentValues bv = new ContentValues();
        bv.put("book", to);
        for (String t : PLAN_TABLES) d.updateWithOnConflict(t, bv, "book=?", a(from), SQLiteDatabase.CONFLICT_REPLACE);
        ArrayList<String[]> kv = new ArrayList<>();
        Cursor c = d.rawQuery("SELECT key,value FROM settings WHERE key GLOB ?", a(Books.prefix(from) + "*"));
        try { while (c.moveToNext()) kv.add(new String[]{c.getString(0), c.getString(1)}); } finally { c.close(); }
        for (String[] x : kv) {
          d.delete("settings", "key=?", a(x[0]));
          setRaw(d, Books.prefix(to) + x[0].substring(Books.prefix(from).length()), x[1]);
        }
      }
      d.delete("settings", "key='ask_owner'", null);
      d.setTransactionSuccessful();
    } finally { d.endTransaction(); }
  }

  void unarchiveAccount(long id) { ContentValues v = new ContentValues(); v.put("archived", 0); getWritableDatabase().update("accounts", v, "id=?", a(id)); }

  // ---------------- Transaksi ----------------

  private static final String[] TX_COLS = {"id", "date", "type", "amount", "category", "note", "account", "to_account", "to_amount"};

  static Tx read(Cursor c) {
    Tx t = new Tx();
    t.id = c.getLong(0); t.date = c.getString(1); t.type = c.getInt(2); t.amount = c.getLong(3);
    t.cat = c.getString(4); t.note = c.getString(5); t.account = c.getLong(6); t.toAccount = c.getLong(7); t.toAmount = c.getLong(8);
    return t;
  }

  /** Transaksi buku aktif: milik akun ini, termasuk transfer masuk dari akun lain. */
  private static final String MINE = "(account=? OR to_account=?)";

  /** Argumen buku untuk MINE, diikuti argumen tambahan. */
  private static String[] mine(String... more) {
    String[] out = new String[2 + (more == null ? 0 : more.length)];
    out[0] = out[1] = Long.toString(book);
    if (more != null) System.arraycopy(more, 0, out, 2, more.length);
    return out;
  }

  /** Argumen yang diawali id buku (untuk "account=?" atau "book=?"). */
  private static String[] bk(String... more) {
    String[] out = new String[1 + (more == null ? 0 : more.length)];
    out[0] = Long.toString(book);
    if (more != null) System.arraycopy(more, 0, out, 1, more.length);
    return out;
  }

  /** Query transaksi di buku aktif. */
  ArrayList<Tx> query(String where, String[] args, String limit) {
    return queryAll(where == null ? MINE : MINE + " AND (" + where + ")", mine(args), limit);
  }

  /** Query transaksi semua akun (cadangan, ekspor). */
  ArrayList<Tx> queryAll(String where, String[] args, String limit) {
    ArrayList<Tx> out = new ArrayList<>();
    Cursor c = getReadableDatabase().query("tx", TX_COLS, where, args, null, null, "date DESC,id DESC", limit);
    try { while (c.moveToNext()) out.add(read(c)); } finally { c.close(); }
    return out;
  }

  ArrayList<Tx> range(String from, String to) { return query("date>=? AND date<=?", a(from, to), null); }

  /** Transaksi satu siklus keuangan (bulan kalender bila siklus mulai tgl 1). */
  ArrayList<Tx> month(String period) { return range(Fmt.cycleStart(period), Fmt.cycleEnd(period)); }

  ArrayList<Tx> all() { return query(null, null, null); }

  ArrayList<Tx> recent(int n) { return query(null, null, Integer.toString(n)); }

  Tx tx(long id) {
    ArrayList<Tx> l = queryAll("id=?", a(id), null);
    return l.isEmpty() ? null : l.get(0);
  }

  long put(Tx t) {
    ContentValues v = new ContentValues();
    v.put("date", t.date); v.put("type", t.type); v.put("amount", t.amount);
    v.put("category", t.type == Model.TRANSFER ? Model.TRANSFER_CAT : t.cat);
    v.put("note", t.note == null ? "" : t.note);
    v.put("account", t.account <= 0 ? 1 : t.account);
    v.put("to_account", t.type == Model.TRANSFER ? t.toAccount : 0);
    v.put("to_amount", t.type == Model.TRANSFER ? Math.max(0, t.toAmount) : 0);
    if (t.id <= 0) return getWritableDatabase().insertOrThrow("tx", null, v);
    getWritableDatabase().update("tx", v, "id=?", a(t.id));
    return t.id;
  }

  /** Catatan terbaru (unik) untuk kategori, sebagai saran cepat di formulir. */
  ArrayList<String> recentNotes(int type, String cat, int limit) {
    ArrayList<String> out = new ArrayList<>();
    Cursor c = getReadableDatabase().rawQuery("SELECT note, MAX(id) m FROM tx WHERE type=? AND category=? AND note<>'' GROUP BY note ORDER BY m DESC LIMIT " + limit, a(type, cat));
    try { while (c.moveToNext()) out.add(c.getString(0)); } finally { c.close(); }
    return out;
  }

  /** Hapus permanen (dipakai "Urungkan" setelah mencatat transaksi baru). */
  void delete(long id) { getWritableDatabase().delete("tx", "id=?", a(id)); }

  // ---------------- Tempat sampah (4.0) ----------------

  static final int TRASH_DAYS = 30;

  /** Memindahkan transaksi ke tempat sampah. Mengembalikan id baris sampah (untuk Urungkan). */
  long moveToTrash(Tx t) {
    SQLiteDatabase d = getWritableDatabase();
    d.beginTransaction();
    try {
      ContentValues v = new ContentValues();
      v.put("deleted", Fmt.today()); v.put("date", t.date); v.put("type", t.type); v.put("amount", t.amount);
      v.put("category", t.cat); v.put("note", t.note == null ? "" : t.note); v.put("account", t.account); v.put("to_account", t.toAccount);
      v.put("to_amount", t.toAmount);
      long id = d.insertOrThrow("trash", null, v);
      d.delete("tx", "id=?", a(t.id));
      d.setTransactionSuccessful();
      return id;
    } finally { d.endTransaction(); }
  }

  static final class Trashed { long id; String deleted; Tx tx; }

  ArrayList<Trashed> trash() {
    ArrayList<Trashed> out = new ArrayList<>();
    Cursor c = getReadableDatabase().query("trash", new String[]{"id", "date", "type", "amount", "category", "note", "account", "to_account", "to_amount", "deleted"}, null, null, null, null, "deleted DESC,id DESC", "500");
    try {
      while (c.moveToNext()) {
        Trashed x = new Trashed();
        x.tx = read(c);
        x.id = x.tx.id; x.tx.id = 0;
        x.deleted = c.getString(9);
        out.add(x);
      }
    } finally { c.close(); }
    return out;
  }

  long trashCount() { return scalar("SELECT COUNT(*) FROM trash"); }

  long count(String table) { return android.database.DatabaseUtils.queryNumEntries(getReadableDatabase(), table); }

  /**
   * Mengembalikan transaksi dari tempat sampah. Akun yang sudah dihapus diganti akun utama; akun yang
   * diarsipkan dibuka lagi; kategori yang sudah dihapus dibuat ulang. Mengembalikan transaksi baru, atau
   * null bila transfer tidak bisa dipulihkan (akun tujuan sama/hilang).
   */
  Tx restoreTrash(long trashId) {
    Trashed found = null;
    Cursor c = getReadableDatabase().query("trash", new String[]{"id", "date", "type", "amount", "category", "note", "account", "to_account", "to_amount", "deleted"}, "id=?", a(trashId), null, null, null);
    try { if (c.moveToFirst()) { found = new Trashed(); found.tx = read(c); found.id = trashId; } } finally { c.close(); }
    if (found == null) return null;
    Tx t = found.tx;
    t.id = 0;
    if (account(t.account) == null) t.account = 1;
    if (t.type == Model.TRANSFER && (account(t.toAccount) == null || t.toAccount == t.account)) return null;
    SQLiteDatabase d = getWritableDatabase();
    d.beginTransaction();
    try {
      ContentValues v = new ContentValues();
      v.put("archived", 0);
      d.update("accounts", v, "id=? OR id=?", a(t.account, t.type == Model.TRANSFER ? t.toAccount : t.account));
      if (t.type != Model.TRANSFER) insertCategory(d, t.type, t.cat, "");
      t.id = put(t);
      d.delete("trash", "id=?", a(trashId));
      d.setTransactionSuccessful();
    } finally { d.endTransaction(); }
    iconCache.clear();
    return t;
  }

  void purgeTrash(long trashId) { getWritableDatabase().delete("trash", "id=?", a(trashId)); }

  void emptyTrash() { getWritableDatabase().delete("trash", null, null); }

  /** Menghapus permanen isi tempat sampah yang lebih tua dari TRASH_DAYS hari. */
  int purgeOldTrash() { return getWritableDatabase().delete("trash", "deleted<?", a(Fmt.addDays(Fmt.today(), -TRASH_DAYS))); }

  /** Jumlah transaksi di buku aktif. */
  long txCount() { return scalar("SELECT COUNT(*) FROM tx WHERE account=? OR to_account=?", mine()); }

  /** Jumlah transaksi semua akun. */
  long txCountAll() { return scalar("SELECT COUNT(*) FROM tx"); }

  /** Saldo buku (akun) aktif dalam mata uangnya: pemasukan − pengeluaran − transfer keluar + transfer masuk. */
  long total() { Account x = account(book); return x == null ? 0 : x.balance; }

  /**
   * Nilai rupiah per 1 unit mata uang (kurs manual; bawaan perkiraan Currency.ref). Hanya dipakai untuk
   * "Total kekayaan" dan saran nominal transfer antar mata uang, tidak pernah untuk laporan.
   */
  double idr(Fmt.Currency c) {
    if (c.code.equals("IDR")) return 1;
    try {
      double v = Double.parseDouble(setting(Books.rateKey(c.code), ""));
      if (v > 0 && !Double.isInfinite(v)) return v;
    } catch (NumberFormatException ignored) {}
    return c.ref;
  }

  void setIdr(Fmt.Currency c, double v) { if (v > 0 && !Double.isInfinite(v) && !c.code.equals("IDR")) set(Books.rateKey(c.code), Double.toString(v)); }

  /** Kurs 1 unit `from` dalam unit `to` dari kurs manual. */
  double rate(Fmt.Currency from, Fmt.Currency to) { return Books.rate(idr(from), idr(to)); }

  long convert(long minor, Fmt.Currency from, Fmt.Currency to) { return Books.convert(minor, from, idr(from), to, idr(to)); }

  /** Total kekayaan semua akun aktif dalam mata uang utama (perkiraan dengan kurs manual). */
  long wealth() {
    long s = 0;
    for (Account x : accounts(false)) s += convert(x.balance, currencyOf(x), Fmt.base);
    return s;
  }

  /** Mata uang yang dipakai akun aktif selain mata uang utama. */
  ArrayList<Fmt.Currency> foreignCurrencies() {
    ArrayList<Fmt.Currency> out = new ArrayList<>();
    for (Account x : accounts(false)) {
      Fmt.Currency c = currencyOf(x);
      if (!c.code.equals(Fmt.base.code) && !out.contains(c)) out.add(c);
    }
    return out;
  }

  /** Transfer antar akun bermata uang berbeda (semua buku), terbaru dulu. */
  ArrayList<Tx> crossTransfers(int limit) {
    ArrayList<Tx> out = new ArrayList<>();
    HashMap<Long, String> cur = new HashMap<>();
    for (Account x : accounts(true)) cur.put(x.id, currencyOf(x).code);
    for (Tx t : queryAll("type=2", null, null)) {
      String f = cur.get(t.account), to = cur.get(t.toAccount);
      if (f != null && to != null && !f.equals(to)) { out.add(t); if (out.size() >= limit) break; }
    }
    return out;
  }

  long spent(String from, String to) { return scalar("SELECT COALESCE(SUM(amount),0) FROM tx WHERE account=? AND type=0 AND date>=? AND date<=?", bk(from, to)); }

  long spentCategory(String category, String period) {
    return scalar("SELECT COALESCE(SUM(amount),0) FROM tx WHERE account=? AND type=0 AND category=? AND date>=? AND date<=?", bk(category, Fmt.cycleStart(period), Fmt.cycleEnd(period)));
  }

  ArrayList<Long> expenseAmounts(String from, String to) {
    ArrayList<Long> out = new ArrayList<>();
    Cursor c = getReadableDatabase().rawQuery("SELECT amount FROM tx WHERE account=? AND type=0 AND date>=? AND date<=?", bk(from, to));
    try { while (c.moveToNext()) out.add(c.getLong(0)); } finally { c.close(); }
    return out;
  }

  int recordedDays(String from, String to) { return (int) scalar("SELECT COUNT(DISTINCT date) FROM tx WHERE (account=? OR to_account=?) AND date>=? AND date<=?", mine(from, to)); }

  String firstDate() {
    Cursor c = getReadableDatabase().rawQuery("SELECT MIN(date) FROM tx WHERE account=? OR to_account=?", mine());
    try { return c.moveToFirst() && !c.isNull(0) ? c.getString(0) : null; } finally { c.close(); }
  }

  /** Rata-rata pengeluaran per bulan dari 3 bulan penuh terakhir yang memiliki data. */
  long avgMonthlyExpense(String currentPeriod) {
    long total = 0;
    int months = 0;
    for (int i = 1; i <= 3; i++) {
      String p = Fmt.addMonths(currentPeriod, -i);
      long s = spent(Fmt.cycleStart(p), Fmt.cycleEnd(p));
      if (s > 0) { total += s; months++; }
    }
    if (months == 0) {
      // Belum ada bulan penuh: perkirakan dari bulan berjalan.
      String today = Fmt.today();
      long s = spent(Fmt.cycleStart(currentPeriod), today);
      int day = Fmt.cycleIndex(today);
      return s == 0 ? 0 : s * Fmt.cycleDays(currentPeriod) / Math.max(1, day);
    }
    return total / months;
  }

  int streak() {
    HashSet<String> dates = new HashSet<>();
    Cursor c = getReadableDatabase().rawQuery("SELECT DISTINCT date FROM tx WHERE (account=? OR to_account=?) AND date>=?", mine(Fmt.addDays(Fmt.today(), -400)));
    try { while (c.moveToNext()) dates.add(c.getString(0)); } finally { c.close(); }
    String d = Fmt.today();
    if (!dates.contains(d)) d = Fmt.addDays(d, -1);
    int n = 0;
    while (dates.contains(d)) { n++; d = Fmt.addDays(d, -1); }
    return n;
  }

  // ---------------- Anggaran (amplop) ----------------

  /** Amplop sebuah siklus. limit = batas efektif (termasuk sisa terbawa dari siklus sebelumnya bila rollover). */
  ArrayList<Budget> budgets(String period) {
    ArrayList<Budget> out = rawBudgets(period);
    for (Budget b : out) {
      b.carry = b.rollover ? carry(b.category, period, 0) : 0;
      b.limit = b.base + b.carry;
    }
    return out;
  }

  private ArrayList<Budget> rawBudgets(String period) {
    ArrayList<Budget> out = new ArrayList<>();
    Cursor c = getReadableDatabase().query("budgets", new String[]{"period", "category", "lim", "rollover"}, "book=? AND period=?", bk(period), null, null, "category");
    try {
      while (c.moveToNext()) {
        Budget b = new Budget();
        b.period = c.getString(0); b.category = c.getString(1); b.base = c.getLong(2); b.limit = b.base; b.rollover = c.getInt(3) != 0;
        out.add(b);
      }
    } finally { c.close(); }
    return out;
  }

  /**
   * Sisa amplop siklus sebelumnya yang terbawa ke `period`: batas efektif siklus lalu dikurangi pemakaiannya,
   * hanya bila positif (kelebihan belanja tidak menjadi "utang amplop"). Rantai dihitung maks. 12 siklus ke belakang.
   */
  long carry(String cat, String period, int depth) {
    String prev = Fmt.addMonths(period, -1);
    Budget pb = null;
    for (Budget x : rawBudgets(prev)) if (x.category.equals(cat)) pb = x;
    if (pb == null) return 0;
    long prevCarry = pb.rollover && depth < 12 ? carry(cat, prev, depth + 1) : 0;
    return Math.max(0, pb.base + prevCarry - spentCategory(cat, prev));
  }

  Budget budget(String period, String cat) {
    for (Budget b : budgets(period)) if (b.category.equals(cat)) return b;
    return null;
  }

  void putBudget(String period, String cat, long limit, boolean rollover) {
    ContentValues v = new ContentValues();
    v.put("book", book); v.put("period", period); v.put("category", cat); v.put("lim", limit); v.put("rollover", rollover ? 1 : 0);
    getWritableDatabase().insertWithOnConflict("budgets", null, v, SQLiteDatabase.CONFLICT_REPLACE);
  }

  void deleteBudget(String period, String cat) { getWritableDatabase().delete("budgets", "book=? AND period=? AND category=?", bk(period, cat)); }

  int copyBudgets(String from, String to) {
    int n = 0;
    for (Budget b : rawBudgets(from)) if (budget(to, b.category) == null) { putBudget(to, b.category, b.base, b.rollover); n++; }
    return n;
  }

  // ---------------- Tagihan ----------------

  ArrayList<Bill> bills() {
    ArrayList<Bill> out = new ArrayList<>();
    Cursor c = getReadableDatabase().query("bills", new String[]{"id", "name", "amount", "kind", "due", "cycles", "paid", "anchor", "freq"}, "book=? AND (cycles=0 OR paid<cycles)", bk(), null, null, "due ASC");
    try {
      while (c.moveToNext()) {
        Bill b = new Bill();
        b.id = c.getLong(0); b.name = c.getString(1); b.amount = c.getLong(2); b.kind = c.getString(3);
        b.due = c.getString(4); b.cycles = c.getInt(5); b.paid = c.getInt(6); b.anchor = c.getInt(7); b.freq = c.getInt(8);
        out.add(b);
      }
    } finally { c.close(); }
    return out;
  }

  void putBill(long id, String name, long amount, String kind, String due, int cycles, int paid, int anchor, int freq) {
    ContentValues v = new ContentValues();
    v.put("name", name); v.put("amount", amount); v.put("kind", kind); v.put("due", due); v.put("cycles", cycles); v.put("paid", paid); v.put("anchor", anchor);
    v.put("freq", Bill.validFreq(freq) ? freq : Bill.FREQ_MONTH);
    if (id == 0) { v.put("book", book); getWritableDatabase().insertOrThrow("bills", null, v); }
    else getWritableDatabase().update("bills", v, "id=?", a(id));
  }

  void deleteBill(long id) { getWritableDatabase().delete("bills", "id=?", a(id)); }

  /** Mencatat pembayaran tagihan sebagai pengeluaran kategori "Tagihan" dan memajukan jatuh tempo satu siklus. */
  Tx payBill(Bill b, long account) {
    Tx t = new Tx();
    SQLiteDatabase d = getWritableDatabase();
    d.beginTransaction();
    try {
      t.date = Fmt.today(); t.type = Model.EXPENSE; t.amount = b.amount; t.cat = "Tagihan"; t.note = b.kind + ": " + b.name; t.account = account;
      t.id = put(t);
      insertCategory(d, 0, "Tagihan", "🧾");
      ContentValues v = new ContentValues();
      v.put("paid", b.paid + 1); v.put("due", b.next(b.due)); v.put("anchor", b.anchorDay());
      d.update("bills", v, "id=?", a(b.id));
      d.setTransactionSuccessful();
    } finally { d.endTransaction(); }
    return t;
  }

  /** Total tagihan yang jatuh tempo sampai n hari lagi (tagihan mingguan bisa muncul beberapa kali). */
  long upcomingTotal(int days) {
    String until = Fmt.addDays(Fmt.today(), days);
    long n = 0;
    for (Bill b : bills()) {
      String due = b.due;
      int left = b.cycles > 0 ? b.cycles - b.paid : Integer.MAX_VALUE, guard = 0;
      while (left-- > 0 && Fmt.validIso(due) && due.compareTo(until) <= 0 && guard++ < 60) { n += b.amount; due = b.next(due); }
    }
    return n;
  }

  // ---------------- Target tabungan ----------------

  ArrayList<Goal> goals() {
    ArrayList<Goal> out = new ArrayList<>();
    Cursor c = getReadableDatabase().rawQuery("SELECT g.id,g.name,g.target,g.deadline,COALESCE((SELECT SUM(amount) FROM contributions WHERE goal_id=g.id),0),g.account FROM goals g WHERE g.book=? ORDER BY g.id DESC", bk());
    HashMap<Long, Long> bal = null;
    try {
      while (c.moveToNext()) {
        Goal g = new Goal();
        g.id = c.getLong(0); g.name = c.getString(1); g.target = c.getLong(2); g.deadline = c.getString(3); g.saved = c.getLong(4); g.account = c.getLong(5);
        if (g.account > 0) {
          if (bal == null) { bal = new HashMap<>(); for (Account x : accounts(true)) bal.put(x.id, x.balance); }
          Long b = bal.get(g.account);
          if (b == null) g.account = 0; else g.saved = Math.max(0, b);
        }
        out.add(g);
      }
    } finally { c.close(); }
    return out;
  }

  /** Id akun yang sudah ditautkan ke target lain (satu akun = satu target). */
  HashSet<Long> linkedAccounts(long exceptGoal) {
    HashSet<Long> out = new HashSet<>();
    Cursor c = getReadableDatabase().rawQuery("SELECT account FROM goals WHERE account>0 AND id<>?", a(exceptGoal));
    try { while (c.moveToNext()) out.add(c.getLong(0)); } finally { c.close(); }
    return out;
  }

  void putGoal(long id, String name, long target, String deadline, long account) {
    ContentValues v = new ContentValues();
    v.put("name", name); v.put("target", target); v.put("deadline", deadline == null ? "" : deadline); v.put("account", Math.max(0, account));
    if (id == 0) { v.put("book", book); getWritableDatabase().insertOrThrow("goals", null, v); }
    else getWritableDatabase().update("goals", v, "id=?", a(id));
  }

  void deleteGoal(long id) {
    SQLiteDatabase d = getWritableDatabase();
    d.beginTransaction();
    try {
      d.delete("contributions", "goal_id=?", a(id));
      d.delete("goals", "id=?", a(id));
      d.setTransactionSuccessful();
    } finally { d.endTransaction(); }
  }

  long saved(long goal) { return scalar("SELECT COALESCE(SUM(amount),0) FROM contributions WHERE goal_id=?", a(goal)); }

  /**
   * Uang di buku aktif yang disisihkan untuk target: alokasi target biasa. Akun tabungan yang ditautkan ke target
   * adalah buku lain, jadi saldonya tidak ada di saldo buku ini (5.1) — kecuali target ditautkan ke akun ini sendiri.
   * Dikurangkan dari saldo untuk mendapat "saldo tersedia".
   */
  long totalSaved() {
    long s = scalar("SELECT COALESCE(SUM(c.amount),0) FROM contributions c JOIN goals g ON g.id=c.goal_id WHERE g.account=0 AND g.book=?", bk());
    if (scalar("SELECT COUNT(*) FROM goals WHERE book=? AND account=?", bk(Long.toString(book))) > 0) s += Math.max(0, total());
    return s;
  }

  void contribute(long goal, long amount) {
    ContentValues v = new ContentValues();
    v.put("goal_id", goal); v.put("amount", amount); v.put("date", Fmt.today());
    getWritableDatabase().insertOrThrow("contributions", null, v);
  }

  // ---------------- Template ----------------

  ArrayList<Template> templates() {
    ArrayList<Template> out = new ArrayList<>();
    Cursor c = getReadableDatabase().query("templates", new String[]{"id", "name", "type", "amount", "category", "note", "account"}, "account=?", bk(), null, null, "id DESC");
    try {
      while (c.moveToNext()) {
        Template t = new Template();
        t.id = c.getLong(0); t.name = c.getString(1); t.type = c.getInt(2); t.amount = c.getLong(3);
        t.cat = c.getString(4); t.note = c.getString(5); t.account = c.getLong(6);
        out.add(t);
      }
    } finally { c.close(); }
    return out;
  }

  void saveTemplate(String name, Tx t) {
    ContentValues v = new ContentValues();
    v.put("name", name); v.put("type", t.type); v.put("amount", t.amount); v.put("category", t.cat); v.put("note", t.note); v.put("account", t.account);
    getWritableDatabase().insertOrThrow("templates", null, v);
  }

  /** Template yang paling sering terpakai 60 hari terakhir (transaksi berjenis, kategori, dan nominal sama). */
  ArrayList<Template> topTemplates(int n) {
    ArrayList<Template> all = templates();
    final HashMap<Long, Long> uses = new HashMap<>();
    String since = Fmt.addDays(Fmt.today(), -60);
    for (Template t : all)
      uses.put(t.id, scalar("SELECT COUNT(*) FROM tx WHERE account=? AND type=? AND category=? AND amount=? AND date>=?", bk(a(t.type, t.cat, t.amount, since))));
    java.util.Collections.sort(all, new java.util.Comparator<Template>() {
      public int compare(Template x, Template y) { int c = Long.compare(uses.get(y.id), uses.get(x.id)); return c != 0 ? c : Long.compare(y.id, x.id); }
    });
    while (all.size() > n) all.remove(all.size() - 1);
    return all;
  }

  Template template(long id) {
    for (Template t : templates()) if (t.id == id) return t;
    return null;
  }

  void deleteTemplate(long id) { getWritableDatabase().delete("templates", "id=?", a(id)); }

  // ---------------- Utang & piutang ----------------

  ArrayList<Debt> debts(boolean openOnly) {
    ArrayList<Debt> out = new ArrayList<>();
    Cursor c = getReadableDatabase().query("debts", new String[]{"id", "person", "direction", "amount", "paid", "due", "note", "created"},
      openOnly ? "book=? AND paid<amount" : "book=?", bk(), null, null, "CASE WHEN paid>=amount THEN 1 ELSE 0 END, CASE WHEN due='' THEN '9999' ELSE due END, id DESC");
    try {
      while (c.moveToNext()) {
        Debt x = new Debt();
        x.id = c.getLong(0); x.person = c.getString(1); x.direction = c.getInt(2); x.amount = c.getLong(3);
        x.paid = c.getLong(4); x.due = c.getString(5); x.note = c.getString(6); x.created = c.getString(7);
        out.add(x);
      }
    } finally { c.close(); }
    return out;
  }

  long debtRemaining(int direction) { return scalar("SELECT COALESCE(SUM(amount-paid),0) FROM debts WHERE book=? AND direction=? AND paid<amount", bk(Integer.toString(direction))); }

  void putDebt(Debt x) {
    ContentValues v = new ContentValues();
    v.put("person", x.person); v.put("direction", x.direction); v.put("amount", x.amount); v.put("paid", x.paid);
    v.put("due", x.due == null ? "" : x.due); v.put("note", x.note == null ? "" : x.note);
    if (x.id == 0) { v.put("created", Fmt.today()); v.put("book", book); getWritableDatabase().insertOrThrow("debts", null, v); }
    else getWritableDatabase().update("debts", v, "id=?", a(x.id));
  }

  /** Mencatat pembayaran utang/piutang; opsional sekaligus membuat transaksi arus kas. */
  void payDebt(Debt x, long amount, boolean record, long account) {
    SQLiteDatabase d = getWritableDatabase();
    d.beginTransaction();
    try {
      ContentValues v = new ContentValues();
      v.put("paid", Math.min(x.amount, x.paid + amount));
      d.update("debts", v, "id=?", a(x.id));
      if (record) {
        Tx t = new Tx();
        t.date = Fmt.today(); t.amount = amount; t.account = account;
        t.type = x.direction == 0 ? Model.EXPENSE : Model.INCOME;
        t.cat = x.direction == 0 ? "Bayar utang" : "Terima piutang";
        t.note = (x.direction == 0 ? "Ke " : "Dari ") + x.person;
        insertCategory(d, t.type, t.cat, "🤝");
        put(t);
      }
      d.setTransactionSuccessful();
    } finally { d.endTransaction(); }
    iconCache.clear();
  }

  void deleteDebt(long id) { getWritableDatabase().delete("debts", "id=?", a(id)); }

  // ---------------- Wishlist ----------------

  ArrayList<Wish> wishes() {
    ArrayList<Wish> out = new ArrayList<>();
    Cursor c = getReadableDatabase().query("wishes", new String[]{"id", "name", "price", "created", "ready", "status", "note"}, "book=?", bk(), null, null, "status, ready, id DESC");
    try {
      while (c.moveToNext()) {
        Wish w = new Wish();
        w.id = c.getLong(0); w.name = c.getString(1); w.price = c.getLong(2); w.created = c.getString(3);
        w.ready = c.getString(4); w.status = c.getInt(5); w.note = c.getString(6);
        out.add(w);
      }
    } finally { c.close(); }
    return out;
  }

  void putWish(Wish w) {
    ContentValues v = new ContentValues();
    v.put("name", w.name); v.put("price", w.price); v.put("ready", w.ready); v.put("status", w.status); v.put("note", w.note == null ? "" : w.note);
    if (w.id == 0) { v.put("created", Fmt.today()); v.put("book", book); getWritableDatabase().insertOrThrow("wishes", null, v); }
    else getWritableDatabase().update("wishes", v, "id=?", a(w.id));
  }

  void setWishStatus(long id, int status) { ContentValues v = new ContentValues(); v.put("status", status); getWritableDatabase().update("wishes", v, "id=?", a(id)); }

  void deleteWish(long id) { getWritableDatabase().delete("wishes", "id=?", a(id)); }

  long wishSaved() { return scalar("SELECT COALESCE(SUM(price),0) FROM wishes WHERE book=? AND status=2", bk()); }

  // ---------------- Pengaturan (ikut dicadangkan) ----------------

  /** Pengaturan; kunci milik buku (Books.scoped) otomatis dibaca/ditulis untuk buku aktif. */
  String setting(String key, String def) {
    Cursor c = getReadableDatabase().rawQuery("SELECT value FROM settings WHERE key=?", a(Books.key(book, key)));
    try { return c.moveToFirst() ? c.getString(0) : def; } finally { c.close(); }
  }

  long settingLong(String key, long def) {
    try { return Long.parseLong(setting(key, Long.toString(def))); } catch (NumberFormatException e) { return def; }
  }

  boolean flag(String key, boolean def) { return settingLong(key, def ? 1 : 0) != 0; }

  void set(String key, Object value) {
    setRaw(getWritableDatabase(), Books.key(book, key), value instanceof Boolean ? (((Boolean) value) ? "1" : "0") : String.valueOf(value));
  }

  private static void setRaw(SQLiteDatabase d, String key, String value) {
    ContentValues v = new ContentValues();
    v.put("key", key);
    v.put("value", value);
    d.insertWithOnConflict("settings", null, v, SQLiteDatabase.CONFLICT_REPLACE);
  }

  // ---------------- Kotak saran: notifikasi & impor (5.0) ----------------

  static final class Suggestion { long id, amount; int type, status; String created = "", date = "", source = "", note = "", raw = "", fp = ""; }

  /** Menambah saran; -1 bila saran dengan sidik jari sama sudah ada (notifikasi yang diposting ulang). */
  long addInbox(Suggestion x) {
    if (scalar("SELECT COUNT(*) FROM inbox WHERE fp=?", x.fp) > 0) return -1;
    ContentValues v = new ContentValues();
    v.put("created", Fmt.today()); v.put("date", x.date); v.put("source", x.source); v.put("type", x.type); v.put("amount", x.amount);
    v.put("note", x.note.length() > 160 ? x.note.substring(0, 160) : x.note);
    v.put("raw", x.raw.length() > 300 ? x.raw.substring(0, 300) : x.raw);
    v.put("fp", x.fp.length() > 80 ? x.fp.substring(0, 80) : x.fp); v.put("status", 0);
    return getWritableDatabase().insertOrThrow("inbox", null, v);
  }

  ArrayList<Suggestion> inbox() {
    ArrayList<Suggestion> out = new ArrayList<>();
    Cursor c = getReadableDatabase().query("inbox", new String[]{"id", "created", "date", "source", "type", "amount", "note", "raw", "fp", "status"}, "status=0", null, null, null, "date DESC,id DESC", "200");
    try {
      while (c.moveToNext()) {
        Suggestion x = new Suggestion();
        x.id = c.getLong(0); x.created = c.getString(1); x.date = c.getString(2); x.source = c.getString(3); x.type = c.getInt(4);
        x.amount = c.getLong(5); x.note = c.getString(6); x.raw = c.getString(7); x.fp = c.getString(8); x.status = c.getInt(9);
        out.add(x);
      }
    } finally { c.close(); }
    return out;
  }

  long inboxCount() { return scalar("SELECT COUNT(*) FROM inbox WHERE status=0"); }

  /** status 1 = dicatat, 2 = diabaikan. */
  void setInboxStatus(long id, int status) {
    ContentValues v = new ContentValues();
    v.put("status", status);
    v.put("raw", ""); // teks asli notifikasi tidak disimpan lagi setelah ditangani
    getWritableDatabase().update("inbox", v, "id=?", a(id));
  }

  /** Saran yang sudah ditangani dihapus setelah 30 hari, yang belum ditangani setelah 60 hari. */
  void purgeInbox() {
    getWritableDatabase().delete("inbox", "(status<>0 AND created<?) OR created<?", a(Fmt.addDays(Fmt.today(), -30), Fmt.addDays(Fmt.today(), -60)));
  }

  /** Kemungkinan sudah dicatat: transaksi berjenis & bernominal sama dalam ±1 hari. */
  boolean likelyRecorded(int type, long amount, String date) {
    return scalar("SELECT COUNT(*) FROM tx WHERE account=? AND type=? AND amount=? AND date>=? AND date<=?", bk(a(type, amount, Fmt.addDays(date, -1), Fmt.addDays(date, 1)))) > 0;
  }

  /** Transaksi berjenis, bernominal, dan bertanggal sama persis sudah ada (deteksi duplikat impor). */
  boolean hasTx(int type, long amount, String date) {
    return scalar("SELECT COUNT(*) FROM tx WHERE account=? AND type=? AND amount=? AND date=?", bk(a(type, amount, date))) > 0;
  }

  /** Kategori yang paling sering dipakai untuk catatan berisi kata kunci dari teks (mis. nama merchant); "" bila tidak ada. */
  String guessCategory(int type, String text) {
    if (type == Model.TRANSFER || text == null) return "";
    for (String w : CsvImport.keywords(text)) {
      Cursor c = getReadableDatabase().rawQuery("SELECT category, COUNT(*) n FROM tx WHERE type=? AND note LIKE ? GROUP BY category ORDER BY n DESC LIMIT 1", a(type, "%" + w + "%"));
      try { if (c.moveToFirst()) return c.getString(0); } finally { c.close(); }
    }
    return "";
  }

  // ---------------- Reset & mata uang (4.0) ----------------

  /** Tabel yang dikosongkan saat reset keuangan (urutan tidak penting; semua dalam satu transaksi). */
  static final String[] DATA_TABLES = {"tx", "trash", "budgets", "bills", "goals", "contributions", "debts", "wishes", "inbox"};
  static final String[] STRUCTURE_TABLES = {"categories", "templates", "accounts"};

  /**
   * Mengembalikan keuangan ke nol seperti instalasi baru: semua transaksi, anggaran, tagihan, target, utang,
   * wishlist, tempat sampah, batas kontrol, asumsi & skenario simulasi dihapus. Nama panggilan selalu
   * dipertahankan; mata uang dan daftar akun/kategori/template hanya bila diminta.
   */
  void resetAll(boolean keepStructure, boolean keepCurrency) {
    String name = setting("name", ""), currency = setting("currency", "IDR"), cycle = setting("cycle_day", "");
    SQLiteDatabase d = getWritableDatabase();
    d.beginTransaction();
    try {
      for (String t : DATA_TABLES) d.delete(t, null, null);
      d.delete("settings", null, null);
      if (!keepStructure) for (String t : STRUCTURE_TABLES) d.delete(t, null, null);
      d.execSQL("DELETE FROM sqlite_sequence WHERE name IN ('tx','trash','bills','goals','contributions','debts','wishes','inbox')");
      if (!keepStructure) d.execSQL("DELETE FROM sqlite_sequence WHERE name IN ('templates','accounts')");
      d.execSQL("INSERT OR IGNORE INTO accounts(id,name,icon,color,archived) VALUES(1,'Dompet utama','👛',0,0)");
      if (keepStructure) { ContentValues v = new ContentValues(); v.put("archived", 0); d.update("accounts", v, "id=1", null); }
      seedCategories(d);
      seedIcons(d);
      if (!name.isEmpty()) { ContentValues v = new ContentValues(); v.put("key", "name"); v.put("value", name); d.insert("settings", null, v); }
      if (!cycle.isEmpty()) { ContentValues v = new ContentValues(); v.put("key", "cycle_day"); v.put("value", cycle); d.insert("settings", null, v); }
      if (keepCurrency && !currency.equals("IDR")) { ContentValues v = new ContentValues(); v.put("key", "currency"); v.put("value", currency); d.insert("settings", null, v); }
      if (!keepCurrency) d.execSQL("UPDATE accounts SET currency='IDR'");
      adoptLegacy(d);
      d.setTransactionSuccessful();
    } finally { d.endTransaction(); }
    reloaded();
  }

  /**
   * Kolom nominal milik buku yang ikut dikonversi saat mata uang akun diganti: {tabel, kolom, syarat (argumen = id buku)}.
   * Kotak saran (inbox) tidak dikonversi: nominalnya mengikuti notifikasi aslinya.
   */
  static final String[][] MONEY_COLUMNS = {
    {"tx", "amount", "account=?"}, {"tx", "to_amount", "to_account=? AND to_amount>0"}, {"trash", "amount", "account=?"},
    {"budgets", "lim", "book=?"}, {"bills", "amount", "book=?"}, {"goals", "target", "book=?"},
    {"contributions", "amount", "goal_id IN (SELECT id FROM goals WHERE book=?)"}, {"templates", "amount", "account=?"},
    {"debts", "amount", "book=?"}, {"debts", "paid", "book=?"}, {"wishes", "price", "book=?"}
  };

  /** Pengaturan bernilai nominal (batas kontrol). Skenario simulasi dikonversi terpisah. */
  static final String[] MONEY_SETTINGS = {"limit_month", "limit_week", "limit_day", "unusual_min", "safe_buffer"};

  /**
   * Mengganti mata uang akun (buku) aktif. rate = nilai 1 unit mata uang lama dalam mata uang baru (1 untuk "hanya
   * ganti simbol"). Semua nominal buku ini dikonversi dalam satu transaksi; transfer dengan akun lain tetap benar
   * karena sisi akun lain disimpan terpisah (to_amount). Bila ada yang melampaui batas, tidak ada yang diubah.
   */
  String changeCurrency(String code, double rate) {
    Fmt.Currency from = Fmt.cur, to = Fmt.currency(code);
    if (!(rate > 0) || Double.isInfinite(rate)) return "Kurs tidak valid";
    SQLiteDatabase d = getWritableDatabase();
    String[] b = bk();
    d.beginTransaction();
    try {
      // Transfer yang nominal sisi lainnya masih "sama dengan amount" dibekukan dulu dalam mata uang lama.
      d.execSQL("UPDATE tx SET to_amount=amount WHERE type=2 AND account=? AND to_amount=0", b);
      d.execSQL("UPDATE tx SET to_amount=amount WHERE type=2 AND to_account=? AND to_amount=0", b);
      d.execSQL("UPDATE trash SET to_amount=amount WHERE type=2 AND account=? AND to_amount=0", b);
      for (String[] mc : MONEY_COLUMNS) {
        Cursor c = d.query(mc[0], new String[]{"rowid", mc[1]}, mc[2], b, null, null, null);
        try {
          while (c.moveToNext()) {
            long v = c.getLong(1), n = Fmt.convert(v, from.dec, to.dec, rate, Fmt.MAX_AMOUNT);
            if (n == Fmt.OVERFLOW) return "Nominal " + Fmt.rp(v) + " menjadi terlalu besar setelah dikonversi. Periksa kurs.";
            if (n == v) continue;
            ContentValues cv = new ContentValues();
            cv.put(mc[1], n);
            d.update(mc[0], cv, "rowid=?", a(c.getLong(0)));
          }
        } finally { c.close(); }
      }
      // Utang yang lunas tetap lunas walau pembulatan berbeda.
      d.execSQL("UPDATE debts SET paid=amount WHERE paid>amount");
      for (String key : MONEY_SETTINGS) {
        long v = settingLong(key, 0);
        if (v > 0) { long n = Fmt.convert(v, from.dec, to.dec, rate, Fmt.MAX_AMOUNT); set(key, n == Fmt.OVERFLOW ? 0 : n); }
      }
      String pre = Books.prefix(book);
      Cursor c = d.rawQuery("SELECT key,value FROM settings WHERE key GLOB ?", a(pre + "sim_*"));
      ArrayList<String[]> sims = new ArrayList<>();
      try { while (c.moveToNext()) sims.add(new String[]{c.getString(0).substring(pre.length()), c.getString(1)}); } finally { c.close(); }
      for (String[] kv : sims) {
        String k = kv[0];
        boolean events = k.equals("sim_ev") || k.matches("sim_s[0-9]e"), input = k.equals("sim_cur") || k.matches("sim_s[0-9]");
        if (events || input) set(k, events ? Simulator.convertEvents(kv[1], from.dec, to.dec, rate) : Simulator.convertInput(kv[1], from.dec, to.dec, rate));
      }
      ContentValues cv = new ContentValues();
      cv.put("currency", to.code);
      d.update("accounts", cv, "id=?", b);
      d.setTransactionSuccessful();
    } finally { d.endTransaction(); }
    Fmt.setCurrency(to.code);
    return null;
  }

  /** Mengganti mata uang utama (hanya untuk Total kekayaan; tidak ada nominal yang diubah). */
  void setBaseCurrency(String code) {
    if (code.equals("IDR")) getWritableDatabase().delete("settings", "key='currency'", null); else set("currency", code);
    Fmt.base = Fmt.currency(code);
  }
}
