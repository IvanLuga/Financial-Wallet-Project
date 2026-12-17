package id.ivan.dompet;

/**
 * SQL skema database. Dipisah agar bisa diuji di luar Android (tests/check_schema.py
 * membaca array di bawah ini secara langsung). Jangan ubah pernyataan versi lama:
 * pengguna yang memperbarui dari v1/v2/v2.5/3.x menjalankan migrasi berurutan.
 */
final class Schema {
  private Schema() {}

  static final int DB_VERSION = 7;
  static final int BACKUP_SCHEMA = 7;

  /** Versi 1 (Dompet 1.x). */
  static final String[] V1 = {
    "CREATE TABLE tx(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT NOT NULL, type INTEGER NOT NULL, amount INTEGER NOT NULL, category TEXT NOT NULL, note TEXT NOT NULL)",
    "CREATE INDEX idx_date ON tx(date)"
  };

  /** Versi 2 (Dompet 2.0): anggaran, tagihan, target, alokasi. */
  static final String[] V2 = {
    "CREATE TABLE budgets(period TEXT NOT NULL,category TEXT NOT NULL,lim INTEGER NOT NULL,PRIMARY KEY(period,category))",
    "CREATE TABLE bills(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,amount INTEGER NOT NULL,kind TEXT NOT NULL,due TEXT NOT NULL,cycles INTEGER NOT NULL,paid INTEGER NOT NULL DEFAULT 0)",
    "CREATE TABLE goals(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,target INTEGER NOT NULL)",
    "CREATE TABLE contributions(id INTEGER PRIMARY KEY AUTOINCREMENT,goal_id INTEGER NOT NULL,amount INTEGER NOT NULL,date TEXT NOT NULL)"
  };

  /** Versi 3 (Dompet 2.5): kategori kustom dan template. Diikuti seedCategories(). */
  static final String[] V3 = {
    "CREATE TABLE categories(type INTEGER NOT NULL CHECK(type IN (0,1)),name TEXT NOT NULL COLLATE NOCASE,PRIMARY KEY(type,name))",
    "CREATE TABLE templates(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,type INTEGER NOT NULL,amount INTEGER NOT NULL,category TEXT NOT NULL,note TEXT NOT NULL)"
  };

  /** Versi 4 (Dompet 3.0): multi-akun, transfer, ikon kategori, tenggat target, utang, wishlist, pengaturan. */
  static final String[] V4 = {
    "ALTER TABLE tx ADD COLUMN account INTEGER NOT NULL DEFAULT 1",
    "ALTER TABLE tx ADD COLUMN to_account INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE categories ADD COLUMN icon TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE goals ADD COLUMN deadline TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE templates ADD COLUMN account INTEGER NOT NULL DEFAULT 1",
    "ALTER TABLE bills ADD COLUMN anchor INTEGER NOT NULL DEFAULT 0",
    "CREATE TABLE accounts(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,icon TEXT NOT NULL DEFAULT '',color INTEGER NOT NULL DEFAULT 0,archived INTEGER NOT NULL DEFAULT 0)",
    "INSERT INTO accounts(id,name,icon,color,archived) VALUES(1,'Dompet utama','👛',0,0)",
    "CREATE TABLE debts(id INTEGER PRIMARY KEY AUTOINCREMENT,person TEXT NOT NULL,direction INTEGER NOT NULL CHECK(direction IN (0,1)),amount INTEGER NOT NULL,paid INTEGER NOT NULL DEFAULT 0,due TEXT NOT NULL DEFAULT '',note TEXT NOT NULL DEFAULT '',created TEXT NOT NULL)",
    "CREATE TABLE wishes(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,price INTEGER NOT NULL,created TEXT NOT NULL,ready TEXT NOT NULL,status INTEGER NOT NULL DEFAULT 0,note TEXT NOT NULL DEFAULT '')",
    "CREATE TABLE settings(key TEXT PRIMARY KEY,value TEXT NOT NULL)",
    "CREATE INDEX idx_tx_category ON tx(category)",
    "CREATE INDEX idx_tx_account ON tx(account)"
  };

  /** Versi 5 (Dompet Ivan 4.0): siklus tagihan fleksibel dan tempat sampah transaksi (30 hari). */
  static final String[] V5 = {
    "ALTER TABLE bills ADD COLUMN freq INTEGER NOT NULL DEFAULT 0",
    "CREATE TABLE trash(id INTEGER PRIMARY KEY AUTOINCREMENT,deleted TEXT NOT NULL,date TEXT NOT NULL,type INTEGER NOT NULL,amount INTEGER NOT NULL,category TEXT NOT NULL,note TEXT NOT NULL,account INTEGER NOT NULL DEFAULT 1,to_account INTEGER NOT NULL DEFAULT 0)"
  };

  /**
   * Versi 6 (Dompet Ivan 5.0): target tertaut akun, amplop dengan sisa terbawa, dan kotak saran transaksi
   * (dari notifikasi bank/e-wallet atau impor CSV) yang menunggu konfirmasi.
   */
  static final String[] V6 = {
    "ALTER TABLE goals ADD COLUMN account INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE budgets ADD COLUMN rollover INTEGER NOT NULL DEFAULT 0",
    "CREATE TABLE inbox(id INTEGER PRIMARY KEY AUTOINCREMENT,created TEXT NOT NULL,date TEXT NOT NULL,source TEXT NOT NULL,type INTEGER NOT NULL,amount INTEGER NOT NULL,note TEXT NOT NULL,raw TEXT NOT NULL DEFAULT '',fp TEXT NOT NULL,status INTEGER NOT NULL DEFAULT 0)",
    "CREATE INDEX idx_inbox_fp ON inbox(fp)"
  };

  /**
   * Versi 7 (Dompet Ivan 5.1): setiap akun adalah buku tersendiri dengan mata uangnya sendiri. Rencana (anggaran,
   * tagihan, target, utang, wishlist) milik satu buku; data lama dipasang ke akun utama (book 1). Transfer antar
   * mata uang menyimpan nominal yang diterima (to_amount). Indeks baru untuk query per buku.
   */
  static final String[] V7 = {
    "ALTER TABLE accounts ADD COLUMN currency TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE accounts ADD COLUMN card INTEGER NOT NULL DEFAULT -1",
    "ALTER TABLE tx ADD COLUMN to_amount INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE trash ADD COLUMN to_amount INTEGER NOT NULL DEFAULT 0",
    "CREATE TABLE budgets_v7(book INTEGER NOT NULL DEFAULT 1,period TEXT NOT NULL,category TEXT NOT NULL,lim INTEGER NOT NULL,rollover INTEGER NOT NULL DEFAULT 0,PRIMARY KEY(book,period,category))",
    "INSERT INTO budgets_v7(book,period,category,lim,rollover) SELECT 1,period,category,lim,rollover FROM budgets",
    "DROP TABLE budgets",
    "ALTER TABLE budgets_v7 RENAME TO budgets",
    "ALTER TABLE bills ADD COLUMN book INTEGER NOT NULL DEFAULT 1",
    "ALTER TABLE goals ADD COLUMN book INTEGER NOT NULL DEFAULT 1",
    "ALTER TABLE debts ADD COLUMN book INTEGER NOT NULL DEFAULT 1",
    "ALTER TABLE wishes ADD COLUMN book INTEGER NOT NULL DEFAULT 1",
    "DROP INDEX IF EXISTS idx_tx_account",
    "CREATE INDEX idx_tx_book ON tx(account,date)",
    "CREATE INDEX idx_tx_to ON tx(to_account)"
  };

  static final String[] EXP = {"Makan & minum", "Transportasi", "Belanja", "Tagihan", "Kesehatan", "Pendidikan", "Hiburan", "Lainnya"};
  static final String[] INC = {"Gaji", "Bonus", "Hadiah", "Saldo awal", "Lainnya"};

  /** Ikon bawaan per nama kategori (emoji). Kategori kustom memakai ikon pilihan pengguna atau huruf awal. */
  static final String[][] DEFAULT_ICONS = {
    {"Makan & minum", "🍜"}, {"Transportasi", "🛵"}, {"Belanja", "🛍️"}, {"Tagihan", "🧾"},
    {"Kesehatan", "💊"}, {"Pendidikan", "📚"}, {"Hiburan", "🎮"}, {"Gaji", "💼"}, {"Bonus", "🎁"},
    {"Hadiah", "🎀"}, {"Saldo awal", "🏦"}, {"Bayar utang", "🤝"}, {"Terima piutang", "🤝"},
    {"Kopi", "☕"}, {"Pulsa & internet", "📶"}, {"Bensin", "⛽"}, {"Freelance", "💻"}, {"Investasi", "📈"}
  };

  static final String[] ICON_CHOICES = {
    "🍜", "☕", "🛵", "⛽", "🚌", "🛍️", "🧾", "💡", "📶", "🏠", "💊", "📚", "🎮", "🎬", "✈️", "🎁",
    "👕", "💇", "🐾", "👶", "🙏", "🤝", "🔧", "📦", "💼", "💻", "📈", "🏦", "💰", "🎀", "⭐", "❤️"
  };

  static final String[] ACCOUNT_ICONS = {"👛", "🏦", "💳", "📱", "💵", "🐷", "📈", "🪙"};
}
