import type {AppLanguageCode, ExpenseCategoryId} from '../types/models';

export interface LanguageOption {
  code: AppLanguageCode;
  nativeLabel: string;
  englishLabel: string;
  bcp47: string;
}

export const LANGUAGE_OPTIONS: LanguageOption[] = [
  {code: 'en', nativeLabel: 'English', englishLabel: 'English', bcp47: 'en-US'},
  {code: 'in', nativeLabel: 'Bahasa Indonesia', englishLabel: 'Indonesian', bcp47: 'id-ID'},
  {code: 'es', nativeLabel: 'Español', englishLabel: 'Spanish', bcp47: 'es-ES'},
  {code: 'pt', nativeLabel: 'Português', englishLabel: 'Portuguese', bcp47: 'pt-BR'},
  {code: 'ja', nativeLabel: '日本語', englishLabel: 'Japanese', bcp47: 'ja-JP'},
  {code: 'ko', nativeLabel: '한국어', englishLabel: 'Korean', bcp47: 'ko-KR'},
  {code: 'hi', nativeLabel: 'हिन्दी', englishLabel: 'Hindi', bcp47: 'hi-IN'},
];

export type TranslationKeys = {
  appName: string;
  allPockets: string;
  allWallets: string;
  pocket: string;
  wallet: string;
  newPocket: string;
  editPocket: string;
  deletePocket: string;
  newWallet: string;
  editWallet: string;
  deleteWallet: string;
  manageWallets: string;
  daily: string;
  weekly: string;
  monthly: string;
  totalSpending: string;
  remainingBudget: string;
  overBudget: string;
  netCashflow: string;
  totalIncome: string;
  spent: string;
  income: string;
  expense: string;
  upload: string;
  camera: string;
  paste: string;
  manual: string;
  exportExcel: string;
  exportPdf: string;
  importHistory: string;
  language: string;
  monthlyStartDay: string;
  scanSettings: string;
  searchPlaceholder: string;
  select: string;
  cancel: string;
  save: string;
  delete: string;
  edit: string;
  done: string;
  add: string;
  apply: string;
  undo: string;
  close: string;
  all: string;
  clearFilter: string;
  noTransactions: string;
  noTransactionsHint: string;
  showWalletBreakdown: string;
  showCategoryBreakdown: string;
  showIncomeSummary: string;
  tapToFlipHint: string;
  walletShare: string;
  categoryBreakdown: string;
  fastLocalScan: string;
  geminiAiScan: string;
  merchant: string;
  amount: string;
  currency: string;
  date: string;
  category: string;
  notes: string;
  monthlyBudget: string;
  noBudget: string;
  optionalBudget: string;
  name: string;
  color: string;
  icon: string;
  selectAll: string;
  selectedCount: string;
  bulkEdit: string;
  bulkDelete: string;
  offlineBanner: string;
  installApp: string;
  reviewBatch: string;
  saveAll: string;
  discard: string;
  convertTo: string;
  manualRate: string;
  pasteZoneTitle: string;
  pasteZoneHint: string;
  pasteClipboardBtn: string;
  categories: Record<ExpenseCategoryId, string>;
};

const EN: TranslationKeys = {
  appName: 'Coin Conquest',
  allPockets: 'All Pockets',
  allWallets: 'All Wallets',
  pocket: 'Pocket',
  wallet: 'Wallet',
  newPocket: 'New Pocket',
  editPocket: 'Edit Pocket',
  deletePocket: 'Delete Pocket',
  newWallet: 'New Wallet',
  editWallet: 'Edit Wallet',
  deleteWallet: 'Delete Wallet',
  manageWallets: 'Manage Wallets',
  daily: 'Daily',
  weekly: 'Weekly',
  monthly: 'Monthly',
  totalSpending: 'Total Spending',
  remainingBudget: 'Remaining Budget',
  overBudget: 'Over Budget',
  netCashflow: 'Net Cashflow',
  totalIncome: 'Total Income',
  spent: 'Spent',
  income: 'Income',
  expense: 'Expense',
  upload: 'Upload',
  camera: 'Camera',
  paste: 'Paste',
  manual: 'Manual',
  exportExcel: 'Export Excel (.xlsx)',
  exportPdf: 'Export PDF Report',
  importHistory: 'Import History (CSV/XLSX)',
  language: 'Language',
  monthlyStartDay: 'Monthly Start Day',
  scanSettings: 'Scan & AI Settings',
  searchPlaceholder: 'Search merchant, notes, category...',
  select: 'Select',
  cancel: 'Cancel',
  save: 'Save',
  delete: 'Delete',
  edit: 'Edit',
  done: 'Done',
  add: 'Add',
  apply: 'Apply',
  undo: 'Undo',
  close: 'Close',
  all: 'All',
  clearFilter: 'Clear filter',
  noTransactions: 'No transactions yet',
  noTransactionsHint: 'Scan a receipt, paste a screenshot, or tap Manual to add your first entry.',
  showWalletBreakdown: 'Show Wallet Filters',
  showCategoryBreakdown: 'Show Category Breakdown',
  showIncomeSummary: 'Show Income Summary',
  tapToFlipHint: 'Tap to switch view',
  walletShare: 'Wallet Share',
  categoryBreakdown: 'Category Breakdown',
  fastLocalScan: 'Fast Scan',
  geminiAiScan: 'Gemini AI',
  merchant: 'Merchant / Payee',
  amount: 'Amount',
  currency: 'Currency',
  date: 'Date',
  category: 'Category',
  notes: 'Notes',
  monthlyBudget: 'Monthly Budget',
  noBudget: 'No budget',
  optionalBudget: 'Optional monthly budget',
  name: 'Name',
  color: 'Color',
  icon: 'Icon',
  selectAll: 'Select All',
  selectedCount: 'selected',
  bulkEdit: 'Bulk Edit',
  bulkDelete: 'Delete',
  offlineBanner: 'Offline mode — local storage & OCR active',
  installApp: 'Install App',
  reviewBatch: 'Review Receipts',
  saveAll: 'Save All',
  discard: 'Discard',
  convertTo: 'Convert to',
  manualRate: 'Edit Rate',
  pasteZoneTitle: 'Paste Receipt Screenshot',
  pasteZoneHint: 'Tap inside the box and use Paste (iOS Safari) or press Ctrl/⌘+V.',
  pasteClipboardBtn: 'Read from Clipboard',
  categories: {
    FOOD_AND_DRINK: 'Food & Drink',
    TRANSPORT: 'Transport',
    SHOPPING: 'Shopping',
    BILLS_AND_UTILITIES: 'Bills & Utilities',
    TRANSFER: 'Transfer',
    OTHER: 'Other',
    SALARY: 'Salary',
    BUSINESS_AND_FREELANCE: 'Business / Freelance',
    INCOMING_TRANSFER: 'Incoming Transfer',
    BONUS_AND_GIFT: 'Bonus / Gift',
    OTHER_INCOME: 'Other Income',
  },
};

const ID: TranslationKeys = {
  ...EN,
  allPockets: 'Semua Kantong',
  allWallets: 'Semua Dompet',
  pocket: 'Kantong',
  wallet: 'Dompet',
  newPocket: 'Kantong Baru',
  editPocket: 'Ubah Kantong',
  deletePocket: 'Hapus Kantong',
  newWallet: 'Dompet Baru',
  editWallet: 'Ubah Dompet',
  deleteWallet: 'Hapus Dompet',
  manageWallets: 'Kelola Dompet',
  daily: 'Harian',
  weekly: 'Mingguan',
  monthly: 'Bulanan',
  totalSpending: 'Total Pengeluaran',
  remainingBudget: 'Sisa Anggaran',
  overBudget: 'Melebihi Anggaran',
  netCashflow: 'Arus Kas Bersih',
  totalIncome: 'Total Pemasukan',
  spent: 'Terpakai',
  income: 'Pemasukan',
  expense: 'Pengeluaran',
  upload: 'Unggah',
  camera: 'Kamera',
  paste: 'Tempel',
  manual: 'Manual',
  exportExcel: 'Ekspor Excel (.xlsx)',
  exportPdf: 'Ekspor Laporan PDF',
  importHistory: 'Impor Riwayat (CSV/XLSX)',
  language: 'Bahasa',
  monthlyStartDay: 'Tanggal Mulai Bulanan',
  scanSettings: 'Pengaturan Pindai & AI',
  searchPlaceholder: 'Cari merchant, catatan, kategori...',
  select: 'Pilih',
  cancel: 'Batal',
  save: 'Simpan',
  delete: 'Hapus',
  edit: 'Ubah',
  done: 'Selesai',
  add: 'Tambah',
  apply: 'Terapkan',
  undo: 'Urungkan',
  close: 'Tutup',
  all: 'Semua',
  clearFilter: 'Hapus filter',
  noTransactions: 'Belum ada transaksi',
  noTransactionsHint: 'Pindai struk, tempel tangkapan layar, atau tekan Manual.',
  showWalletBreakdown: 'Tampilkan Filter Dompet',
  showCategoryBreakdown: 'Tampilkan Rincian Kategori',
  showIncomeSummary: 'Tampilkan Ringkasan Pemasukan',
  tapToFlipHint: 'Ketuk untuk ganti tampilan',
  walletShare: 'Porsi Dompet',
  categoryBreakdown: 'Rincian Kategori',
  fastLocalScan: 'Pindai Cepat',
  geminiAiScan: 'Gemini AI',
  merchant: 'Merchant / Penerima',
  amount: 'Nominal',
  currency: 'Mata Uang',
  date: 'Tanggal',
  category: 'Kategori',
  notes: 'Catatan',
  monthlyBudget: 'Anggaran Bulanan',
  noBudget: 'Tanpa anggaran',
  optionalBudget: 'Anggaran bulanan opsional',
  name: 'Nama',
  color: 'Warna',
  icon: 'Ikon',
  selectAll: 'Pilih Semua',
  selectedCount: 'dipilih',
  bulkEdit: 'Ubah Massal',
  bulkDelete: 'Hapus',
  offlineBanner: 'Mode offline — penyimpanan lokal & OCR aktif',
  installApp: 'Pasang Aplikasi',
  reviewBatch: 'Tinjau Struk',
  saveAll: 'Simpan Semua',
  discard: 'Buang',
  convertTo: 'Konversi ke',
  manualRate: 'Ubah Kurs',
  pasteZoneTitle: 'Tempel Tangkapan Layar Struk',
  pasteZoneHint: 'Ketuk kotak di bawah lalu pilih Tempel (iOS Safari) atau Ctrl/⌘+V.',
  pasteClipboardBtn: 'Baca dari Clipboard',
  categories: {
    FOOD_AND_DRINK: 'Makan & Minum',
    TRANSPORT: 'Transportasi',
    SHOPPING: 'Belanja',
    BILLS_AND_UTILITIES: 'Tagihan & Utilitas',
    TRANSFER: 'Transfer',
    OTHER: 'Lainnya',
    SALARY: 'Gaji',
    BUSINESS_AND_FREELANCE: 'Bisnis / Freelance',
    INCOMING_TRANSFER: 'Transfer Masuk',
    BONUS_AND_GIFT: 'Bonus / Hadiah',
    OTHER_INCOME: 'Pemasukan Lainnya',
  },
};

const ES: TranslationKeys = {
  ...EN,
  allPockets: 'Todos los Bolsillos',
  allWallets: 'Todas las Carteras',
  pocket: 'Bolsillo',
  wallet: 'Cartera',
  newPocket: 'Nuevo Bolsillo',
  editPocket: 'Editar Bolsillo',
  deletePocket: 'Eliminar Bolsillo',
  newWallet: 'Nueva Cartera',
  editWallet: 'Editar Cartera',
  deleteWallet: 'Eliminar Cartera',
  manageWallets: 'Gestionar Carteras',
  daily: 'Diario',
  weekly: 'Semanal',
  monthly: 'Mensual',
  totalSpending: 'Gasto Total',
  remainingBudget: 'Presupuesto Restante',
  overBudget: 'Excedido',
  netCashflow: 'Flujo Neto',
  totalIncome: 'Ingreso Total',
  spent: 'Gastado',
  income: 'Ingreso',
  expense: 'Gasto',
  upload: 'Subir',
  camera: 'Cámara',
  paste: 'Pegar',
  manual: 'Manual',
  language: 'Idioma',
  monthlyStartDay: 'Día de Inicio Mensual',
  searchPlaceholder: 'Buscar comercio, notas, categoría...',
  select: 'Seleccionar',
  cancel: 'Cancelar',
  save: 'Guardar',
  delete: 'Eliminar',
  edit: 'Editar',
  done: 'Listo',
  apply: 'Aplicar',
  undo: 'Deshacer',
  close: 'Cerrar',
  all: 'Todo',
  noTransactions: 'Sin transacciones aún',
  categoryBreakdown: 'Desglose por Categoría',
  convertTo: 'Convertir a',
  saveAll: 'Guardar Todo',
  categories: {
    FOOD_AND_DRINK: 'Comida y Bebida',
    TRANSPORT: 'Transporte',
    SHOPPING: 'Compras',
    BILLS_AND_UTILITIES: 'Facturas y Servicios',
    TRANSFER: 'Transferencia',
    OTHER: 'Otros',
    SALARY: 'Salario',
    BUSINESS_AND_FREELANCE: 'Negocio / Freelance',
    INCOMING_TRANSFER: 'Transferencia Entrante',
    BONUS_AND_GIFT: 'Bono / Regalo',
    OTHER_INCOME: 'Otros Ingresos',
  },
};

const PT: TranslationKeys = {
  ...EN,
  allPockets: 'Todos os Bolsos',
  allWallets: 'Todas as Carteiras',
  pocket: 'Bolso',
  wallet: 'Carteira',
  newPocket: 'Novo Bolso',
  editPocket: 'Editar Bolso',
  deletePocket: 'Excluir Bolso',
  newWallet: 'Nova Carteira',
  editWallet: 'Editar Carteira',
  deleteWallet: 'Excluir Carteira',
  manageWallets: 'Gerenciar Carteiras',
  daily: 'Diário',
  weekly: 'Semanal',
  monthly: 'Mensal',
  totalSpending: 'Gasto Total',
  remainingBudget: 'Orçamento Restante',
  overBudget: 'Acima do Orçamento',
  netCashflow: 'Fluxo Líquido',
  totalIncome: 'Receita Total',
  spent: 'Gasto',
  income: 'Receita',
  expense: 'Despesa',
  upload: 'Enviar',
  camera: 'Câmera',
  paste: 'Colar',
  manual: 'Manual',
  language: 'Idioma',
  monthlyStartDay: 'Dia de Início Mensal',
  searchPlaceholder: 'Buscar local, notas, categoria...',
  select: 'Selecionar',
  cancel: 'Cancelar',
  save: 'Salvar',
  delete: 'Excluir',
  edit: 'Editar',
  done: 'Concluir',
  apply: 'Aplicar',
  undo: 'Desfazer',
  close: 'Fechar',
  all: 'Tudo',
  noTransactions: 'Nenhuma transação ainda',
  categoryBreakdown: 'Divisão por Categoria',
  convertTo: 'Converter para',
  saveAll: 'Salvar Tudo',
  categories: {
    FOOD_AND_DRINK: 'Alimentação',
    TRANSPORT: 'Transporte',
    SHOPPING: 'Compras',
    BILLS_AND_UTILITIES: 'Contas e Serviços',
    TRANSFER: 'Transferência',
    OTHER: 'Outros',
    SALARY: 'Salário',
    BUSINESS_AND_FREELANCE: 'Negócio / Freelance',
    INCOMING_TRANSFER: 'Transferência Recebida',
    BONUS_AND_GIFT: 'Bônus / Presente',
    OTHER_INCOME: 'Outras Receitas',
  },
};

const JA: TranslationKeys = {
  ...EN,
  allPockets: 'すべてのポケット',
  allWallets: 'すべてのウォレット',
  pocket: 'ポケット',
  wallet: 'ウォレット',
  newPocket: '新規ポケット',
  editPocket: 'ポケットを編集',
  deletePocket: 'ポケットを削除',
  newWallet: '新規ウォレット',
  editWallet: 'ウォレットを編集',
  deleteWallet: 'ウォレットを削除',
  manageWallets: 'ウォレット管理',
  daily: '日別',
  weekly: '週別',
  monthly: '月別',
  totalSpending: '総支出',
  remainingBudget: '残り予算',
  overBudget: '予算超過',
  netCashflow: '純収支',
  totalIncome: '総収入',
  spent: '支出',
  income: '収入',
  expense: '支出',
  upload: 'アップロード',
  camera: 'カメラ',
  paste: '貼り付け',
  manual: '手入力',
  language: '言語',
  monthlyStartDay: '月次開始日',
  searchPlaceholder: '店舗・メモ・カテゴリを検索...',
  select: '選択',
  cancel: 'キャンセル',
  save: '保存',
  delete: '削除',
  edit: '編集',
  done: '完了',
  apply: '適用',
  undo: '元に戻す',
  close: '閉じる',
  all: 'すべて',
  noTransactions: '取引はまだありません',
  categoryBreakdown: 'カテゴリ別内訳',
  convertTo: '換算先:',
  saveAll: 'すべて保存',
  categories: {
    FOOD_AND_DRINK: '食費',
    TRANSPORT: '交通費',
    SHOPPING: '買い物',
    BILLS_AND_UTILITIES: '光熱費・請求',
    TRANSFER: '振込',
    OTHER: 'その他',
    SALARY: '給与',
    BUSINESS_AND_FREELANCE: '事業・フリーランス',
    INCOMING_TRANSFER: '入金振込',
    BONUS_AND_GIFT: '賞与・ギフト',
    OTHER_INCOME: 'その他収入',
  },
};

const KO: TranslationKeys = {
  ...EN,
  allPockets: '모든 포켓',
  allWallets: '모든 지갑',
  pocket: '포켓',
  wallet: '지갑',
  newPocket: '새 포켓',
  editPocket: '포켓 편집',
  deletePocket: '포켓 삭제',
  newWallet: '새 지갑',
  editWallet: '지갑 편집',
  deleteWallet: '지갑 삭제',
  manageWallets: '지갑 관리',
  daily: '일간',
  weekly: '주간',
  monthly: '월간',
  totalSpending: '총 지출',
  remainingBudget: '남은 예산',
  overBudget: '예산 초과',
  netCashflow: '순 현금흐름',
  totalIncome: '총 수입',
  spent: '지출',
  income: '수입',
  expense: '지출',
  upload: '업로드',
  camera: '카메라',
  paste: '붙여넣기',
  manual: '직접 입력',
  language: '언어',
  monthlyStartDay: '월 시작일',
  searchPlaceholder: '가맹점, 메모, 카테고리 검색...',
  select: '선택',
  cancel: '취소',
  save: '저장',
  delete: '삭제',
  edit: '편집',
  done: '완료',
  apply: '적용',
  undo: '실행 취소',
  close: '닫기',
  all: '전체',
  noTransactions: '거래 내역이 없습니다',
  categoryBreakdown: '카테고리별 내역',
  convertTo: '환산:',
  saveAll: '모두 저장',
  categories: {
    FOOD_AND_DRINK: '식비',
    TRANSPORT: '교통',
    SHOPPING: '쇼핑',
    BILLS_AND_UTILITIES: '공과금',
    TRANSFER: '이체',
    OTHER: '기타',
    SALARY: '급여',
    BUSINESS_AND_FREELANCE: '사업 / 프리랜서',
    INCOMING_TRANSFER: '입금 이체',
    BONUS_AND_GIFT: '보너스 / 선물',
    OTHER_INCOME: '기타 수입',
  },
};

const HI: TranslationKeys = {
  ...EN,
  allPockets: 'सभी पॉकेट',
  allWallets: 'सभी वॉलेट',
  pocket: 'पॉकेट',
  wallet: 'वॉलेट',
  newPocket: 'नया पॉकेट',
  editPocket: 'पॉकेट संपादित करें',
  deletePocket: 'पॉकेट हटाएँ',
  newWallet: 'नया वॉलेट',
  editWallet: 'वॉलेट संपादित करें',
  deleteWallet: 'वॉलेट हटाएँ',
  manageWallets: 'वॉलेट प्रबंधित करें',
  daily: 'दैनिक',
  weekly: 'साप्ताहिक',
  monthly: 'मासिक',
  totalSpending: 'कुल खर्च',
  remainingBudget: 'शेष बजट',
  overBudget: 'बजट से अधिक',
  netCashflow: 'शुद्ध नकदी प्रवाह',
  totalIncome: 'कुल आय',
  spent: 'खर्च',
  income: 'आय',
  expense: 'खर्च',
  upload: 'अपलोड',
  camera: 'कैमरा',
  paste: 'पेस्ट',
  manual: 'मैनुअल',
  language: 'भाषा',
  monthlyStartDay: 'मासिक प्रारंभ दिन',
  searchPlaceholder: 'व्यापारी, नोट्स, श्रेणी खोजें...',
  select: 'चुनें',
  cancel: 'रद्द करें',
  save: 'सहेजें',
  delete: 'हटाएँ',
  edit: 'संपादित करें',
  done: 'पूर्ण',
  apply: 'लागू करें',
  undo: 'पूर्ववत करें',
  close: 'बंद करें',
  all: 'सभी',
  noTransactions: 'अभी कोई लेन-देन नहीं',
  categoryBreakdown: 'श्रेणी विभाजन',
  convertTo: 'बदलें:',
  saveAll: 'सभी सहेजें',
  categories: {
    FOOD_AND_DRINK: 'भोजन और पेय',
    TRANSPORT: 'परिवहन',
    SHOPPING: 'खरीदारी',
    BILLS_AND_UTILITIES: 'बिल और सेवाएँ',
    TRANSFER: 'ट्रांसफर',
    OTHER: 'अन्य',
    SALARY: 'वेतन',
    BUSINESS_AND_FREELANCE: 'व्यवसाय / फ्रीलांस',
    INCOMING_TRANSFER: 'आवक ट्रांसफर',
    BONUS_AND_GIFT: 'बोनस / उपहार',
    OTHER_INCOME: 'अन्य आय',
  },
};

export const TRANSLATIONS: Record<AppLanguageCode, TranslationKeys> = {
  en: EN,
  in: ID,
  es: ES,
  pt: PT,
  ja: JA,
  ko: KO,
  hi: HI,
};

export function getBcp47Locale(lang: AppLanguageCode): string {
  return LANGUAGE_OPTIONS.find((l) => l.code === lang)?.bcp47 ?? 'en-US';
}
