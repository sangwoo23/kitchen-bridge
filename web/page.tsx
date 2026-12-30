"use client";
import { useState, useEffect, useRef, useCallback } from "react";
import {
  connect,
  identify,
  extract,
  features,
  isSpring,
  login,
  type Account,
} from "./connection";
import { Fridge } from "./FridgePanel";
import { scaleRecipe } from "./domain.mjs";
import { safeSource } from "./book.mjs";
import { samples } from "./seeds";
import { importKind, parseLines } from "./paste.mjs";
import {
  Refrigerator,
  ArrowLeftRight,
  Clapperboard,
  Heart,
  ChevronRight,
  UserRound,
  BookOpen,
  Plus,
  Search,
  ArrowUpRight,
  ArrowRight,
  ChefHat,
  Clock,
  Users,
  SlidersHorizontal,
  LockKeyhole,
  Globe,
  ChevronDown,
  ChevronLeft,
  X,
  Minus,
  Check,
  Leaf,
  LayoutGrid,
  History,
  FileCode2,
  Trash2,
  PenLine,
  RotateCcw,
  CheckCircle2,
  LoaderCircle,
  Link2,
  Utensils,
  CookingPot,
  Info,
} from "lucide-react";
function dishImage(name: string) {
  return new URL(`./${name}.jpg`, import.meta.url).href;
}
type Item = {
  name: string;
  quantity: number | null;
  unit: string | null;
  note?: string | null;
};
type Content = {
  name: string;
  category: string;
  servings: number | null;
  ingredients: Item[];
  steps: string[];
  changeNote?: string;
};
type Recipe = Content & {
  id: string;
  image: string;
  time: number | null;
  description: string;
  currentVersionNo: number;
  createdAt: string;
  sourceType?: string;
  sourceUrl?: string | null;
  sourceText?: string | null;
  version?: Content & { versionNo: number; createdAt: string };
};
const copy = {
  ko: {
    recent: "최근 수정",
    add: "레시피 저장",
    intro:
      "발견한 레시피를 한곳에 모으고,\n오늘의 식탁에 맞게 분량을 조절해 보세요.",
    all: "전체",
    search: "이름, 재료, 카테고리로 검색",
    sortName: "이름순",
    min: "분",
    serves: "인분",
    noResults: "아직 일치하는 레시피가 없어요.",
    clear: "검색 초기화",
    newHint: "첫 번째 레시피를 저장해 보세요.",
    original: "레시피는 작성된 언어 그대로 표시됩니다.",
    load: "레시피를 불러오는 중",
    retry: "다시 시도",
    close: "닫기",
    ingredients: "재료",
    steps: "만드는 방법",
    scale: "오늘은 몇 인분인가요?",
    scaleNote: "필요한 만큼, 재료의 양도 함께.",
    portion: "인분 기준",
    weight: "재료 중량 기준",
    target: "만들 인분",
    targetWeight: "목표 수량",
    base: "기준 재료",
    calculate: "분량 계산",
    preview: "계산 미리보기",
    unchanged: "저장된 원본은 바뀌지 않아요.",
    reset: "원래 분량",
    edit: "수정",
    history: "수정 이력",
    delete: "삭제",
    source: "출처",
    manual: "직접 작성",
    save: "저장하기",
    saving: "저장 중",
    cancel: "취소",
    newTitle: "새 레시피 저장",
    editTitle: "레시피 수정",
    formHint: "재료와 조리법을 기록해 나만의 레시피로 남겨보세요.",
    name: "레시피 이름",
    namePlaceholder: "예: 버터 갈릭 치킨 스테이크",
    category: "카테고리",
    categoryPlaceholder: "예: 메인 요리",
    originalPortion: "기본 인분",
    ingredientName: "재료명",
    quantity: "수량",
    unit: "단위",
    note: "메모 · 예: 약간",
    addIngredient: "재료 추가",
    addStep: "단계 추가",
    stepPlaceholder: "조리 방법을 입력해 주세요.",
    changeNote: "변경 메모",
    sourceUrl: "출처 URL (선택)",
    sourceText: "원문 (선택)",
    sourceHint:
      "원문은 참고용으로 보관됩니다. 재료와 과정은 직접 확인해 입력해 주세요.",
    saved: "레시피를 저장했어요.",
    updated: "새 버전으로 저장했어요.",
    deleted: "레시피를 삭제했어요.",
    restored: "이전 내용을 새 버전으로 복원했어요.",
    historyHint: "이전 레시피를 확인하고 새 버전으로 복원할 수 있어요.",
    restore: "이 버전 복원",
    current: "현재",
    deleteTitle: "이 레시피를 삭제할까요?",
    deleteHint: "보관함에서 제거됩니다. 이 작업은 되돌릴 수 없어요.",
    confirmDelete: "삭제하기",
    scaleDone: "분량을 계산했어요.",
    unknown: "수량 미지정",
    sample: "SAMPLE RECIPE",
    own: "MY RECIPE",
    photo: "이미지는 플레이팅 예시입니다.",
    back: "보관함으로",
    nonSaved: "저장되지 않은 변경사항이 사라집니다. 닫을까요?",
    language: "표시 언어",
    addRemove: "재료 삭제",
    stepRemove: "단계 삭제",
  },
  ja: {
    recent: "最近の更新",
    add: "レシピを保存",
    intro:
      "お気に入りのレシピをひとつに。\n今日の食卓に合わせて、分量も自由に。",
    all: "すべて",
    search: "名前・材料・カテゴリーで検索",
    sortName: "名前順",
    min: "分",
    serves: "人分",
    noResults: "一致するレシピがありません。",
    clear: "検索をリセット",
    newHint: "最初のレシピを保存してみましょう。",
    original: "レシピは登録した言語のまま表示されます。",
    load: "レシピを読み込み中",
    retry: "再試行",
    close: "閉じる",
    ingredients: "材料",
    steps: "作り方",
    scale: "今日は何人分つくる？",
    scaleNote: "必要な分だけ、材料もぴったり。",
    portion: "人数から計算",
    weight: "材料の量から計算",
    target: "つくる人数",
    targetWeight: "目標の数量",
    base: "基準の材料",
    calculate: "分量を計算",
    preview: "計算プレビュー",
    unchanged: "保存したレシピは変更されません。",
    reset: "元の分量",
    edit: "編集",
    history: "更新履歴",
    delete: "削除",
    source: "出典",
    manual: "手動で作成",
    save: "保存する",
    saving: "保存中",
    cancel: "キャンセル",
    newTitle: "新しいレシピを保存",
    editTitle: "レシピを編集",
    formHint: "材料と手順を記録して、自分のレシピとして残しましょう。",
    name: "レシピ名",
    namePlaceholder: "例：バターガーリックチキン",
    category: "カテゴリー",
    categoryPlaceholder: "例：メイン",
    originalPortion: "基本の人数",
    ingredientName: "材料名",
    quantity: "数量",
    unit: "単位",
    note: "メモ・例：少々",
    addIngredient: "材料を追加",
    addStep: "手順を追加",
    stepPlaceholder: "作り方を入力してください。",
    changeNote: "変更メモ",
    sourceUrl: "出典URL（任意）",
    sourceText: "原文（任意）",
    sourceHint:
      "原文は参考用に保管します。材料と手順は確認して入力してください。",
    saved: "レシピを保存しました。",
    updated: "新しいバージョンを保存しました。",
    deleted: "レシピを削除しました。",
    restored: "以前の内容を新しいバージョンとして復元しました。",
    historyHint: "以前の内容を確認し、新しいバージョンとして復元できます。",
    restore: "このバージョンを復元",
    current: "現在",
    deleteTitle: "このレシピを削除しますか？",
    deleteHint: "レシピブックから削除されます。この操作は取り消せません。",
    confirmDelete: "削除する",
    scaleDone: "分量を計算しました。",
    unknown: "数量未指定",
    sample: "SAMPLE RECIPE",
    own: "MY RECIPE",
    photo: "写真は盛り付けのイメージです。",
    back: "レシピブックへ",
    nonSaved: "保存されていない変更が失われます。閉じますか？",
    language: "表示言語",
    addRemove: "材料を削除",
    stepRemove: "手順を削除",
  },
};
function Modal({
  children,
  close,
  className = "",
}: {
  children: React.ReactNode;
  close: () => void;
  className?: string;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const d = ref.current;
    d?.showModal();
    return () => d?.close();
  }, []);
  return (
    <dialog
      aria-label={className}
      ref={ref}
      className={"modal " + className}
      onCancel={(e) => {
        e.preventDefault();
        close();
      }}
      onClick={(e) => {
        if (e.target === e.currentTarget) close();
      }}
    >
      {children}
    </dialog>
  );
}
const num = (n: any) =>
  n == null
    ? ""
    : new Intl.NumberFormat("en", { maximumFractionDigits: 4 }).format(n);
export default function Home() {
  const [lang, setLang] = useState<"ko" | "ja">("ko"),
    [items, setItems] = useState<Recipe[]>([]),
    [loading, setLoading] = useState(true),
    [error, setError] = useState(""),
    [toast, setToast] = useState(""),
    [query, setQuery] = useState(""),
    [category, setCategory] = useState(""),
    [sort, setSort] = useState("new"),
    [nav, setNav] = useState("book"),
    [modal, setModal] = useState(""),
    [selected, setSelected] = useState<Recipe | null>(null),
    [busy, setBusy] = useState(false),
    [scaleMode, setScaleMode] = useState("portion"),
    [target, setTarget] = useState("3"),
    [base, setBase] = useState(0),
    [scaled, setScaled] = useState<any>(null),
    [versions, setVersions] = useState<any[]>([]),
    [historyView, setHistoryView] = useState<any>(null),
    [form, setForm] = useState<Content>({
      name: "",
      category: "",
      servings: 2,
      ingredients: [{ name: "", quantity: null, unit: "g", note: "" }],
      steps: [""],
      changeNote: "",
    }),
    [origin, setOrigin] = useState("MANUAL"),
    [sourceUrl, setSourceUrl] = useState(""),
    [sourceText, setSourceText] = useState(""),
    [editing, setEditing] = useState(false),
    [dirty, setDirty] = useState(false),
    [checked, setChecked] = useState<number[]>([]);
  const t = copy[lang],
    formRef = useRef<HTMLFormElement>(null),
    searchRef = useRef<HTMLInputElement>(null);
  const [account, setAccount] = useState<Account | null>(null);
  const [featured, setFeatured] = useState(0),
    [step, setStep] = useState(0),
    [paste, setPaste] = useState(""),
    [signup, setSignup] = useState(false);
  const [starred, setStarred] = useState<string[]>([]);
  const tr = (a: string, b: string) => (lang === "ja" ? b : a);
  const kind = importKind(paste);
  const textTooLong = kind === "text" && new TextEncoder().encode(paste).length > 24000;
  const aiStatus = !account?.allowed
    ? tr("AI는 허용된 계정에서만 쓸 수 있어요.", "AIは許可されたアカウントでのみ使えます。")
    : account.video && account.ai ? tr("영상·음성 분석, 설명란·텍스트 추출과 재료 대체 추천을 쓸 수 있어요.", "動画・音声の分析、概要欄・テキストの抽出、代替食材の提案が使えます。")
    : account.video ? tr("영상·음성 분석을 쓸 수 있어요.", "動画・音声を分析できます。")
    : !account.ai ? tr("AI 연결 설정을 확인해 주세요.", "AIの接続設定を確認してください。")
    : account.youtube ? tr("텍스트와 YouTube 설명에서 추출할 수 있어요.", "テキストとYouTubeの概要欄から抽出できます。")
    : tr("텍스트 추출을 사용할 수 있어요.", "テキストから抽出できます。");
  const remaining = tr(
    "오늘 남은 AI 요청 " + (account?.remaining ?? 0) + "회 · 일본 시간 자정에 초기화",
    "今日のAI利用枠は残り" + (account?.remaining ?? 0) + "回です。日本時間の午前0時にリセットされます。",
  );
  const demo = samples(lang);
  const hero = demo[featured];
  const sample = selected?.id.startsWith("seed-");
  const storage = !account
    ? t.load
    : account?.mode === "browser"
      ? tr("이 브라우저에 저장", "このブラウザに保存")
      : account?.mode === "spring"
        ? account.name
        : tr("계정에 저장", "アカウントに保存");
  useEffect(() => {
    const opt = new URLSearchParams(location.search).get("lang");
    let preferred = opt || navigator.language;
    try {
      preferred = opt || localStorage.getItem("kb-language") || preferred;
    } catch {}
    setLang(preferred.startsWith("ja") ? "ja" : "ko");
    try {
      const list = JSON.parse(localStorage.getItem("kb-stars") || "[]");
      if (Array.isArray(list)) setStarred(list);
    } catch {}
    identify()
      .then(setAccount)
      .catch((e) => {
        setError(e.message);
        setLoading(false);
      });
  }, []);
  useEffect(() => {
    document.documentElement.lang = lang;
    document.title =
      lang === "ja"
        ? "Kitchen Bridge · レシピ帳"
        : "Kitchen Bridge · 나의 레시피북";
  }, [lang]);
  useEffect(() => {
    if (toast) {
      const id = setTimeout(() => setToast(""), 3000);
      return () => clearTimeout(id);
    }
  }, [toast]);
  function favorite(id: string) {
    const next = starred.includes(id)
      ? starred.filter((i) => i !== id)
      : [...starred, id];
    setStarred(next);
    try {
      localStorage.setItem("kb-stars", JSON.stringify(next));
    } catch {}
  }
  async function request(path = "", opts: any = {}) {
    const seed = demo.find(
      (d) => path === "/" + d.id || path === "/" + d.id + "/scale",
    );
    if (seed)
      return path.endsWith("/scale")
        ? scaleRecipe(seed.version, JSON.parse(opts.body))
        : seed;
    if (!account) throw new Error(t.load);
    const result = await connect(account, path, opts, lang);
    if (result?.version)
      return {
        ...result,
        id: String(result.id),
        image: result.image || "custom",
      };
    return result;
  }
  async function load() {
    if (!account) return;
    setLoading(true);
    setError("");
    try {
      const data = await request("?size=100");
      let all = data.items;
      for (let p = 1; p < data.totalPages; p++) {
        const next = await request("?size=100&page=" + p);
        all = all.concat(next.items);
      }
      setItems(
        all.map((r: any) => ({
          ...r,
          id: String(r.id),
          image: r.image || "custom",
        })),
      );
    } catch (e: any) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }
  useEffect(() => {
    load();
  }, [account]);
  const feed: Recipe[] = [...items, ...demo];
  const shown = feed.filter(
    (r) =>
      nav === "book" ||
      (nav === "mine" && !r.id.startsWith("seed-")) ||
      (nav === "star" && starred.includes(r.id)),
  );
  const categories = [...new Set(shown.map((r) => r.category).filter(Boolean))];
  const filtered = shown
    .filter((r) => {
      const q = query.toLowerCase().trim();
      return (
        (!category || r.category === category) &&
        [r.name, r.category, ...r.ingredients.map((i) => i.name)]
          .join(" ")
          .toLowerCase()
          .includes(q)
      );
    })
    .sort((a, b) =>
      sort === "name"
        ? a.name.localeCompare(b.name, lang)
        : String((b as any).updatedAt || b.createdAt).localeCompare(
            String((a as any).updatedAt || a.createdAt),
          ),
    );
  function changeLang() {
    const next = lang === "ko" ? "ja" : "ko";
    setLang(next);
    setCategory("");
    setQuery("");
    try {
      localStorage.setItem("kb-language", next);
    } catch {}
    const url = new URL(location.href);
    url.searchParams.set("lang", next);
    window.history.replaceState(null, "", url);
  }
  function switchTab(tab: string) {
    setNav(tab);
    setCategory("");
    setQuery("");
    setError("");
  }
  function go(tab: string) {
    switchTab(tab);
    setTimeout(
      () =>
        document
          .getElementById("collection")
          ?.scrollIntoView({ behavior: "smooth" }),
      0,
    );
  }
  async function refreshQuota() {
    const flags = await features().catch(() => ({remaining:0}));
    setAccount(previous => previous?.mode==="spring" ? {...previous,...flags} : previous);
  }
  async function importText(ai = false, video = false) {
    if (busy || kind === "empty" || kind === "invalid") return;
    if (!ai && kind !== "text") return;
    if (ai && (!account?.remaining || textTooLong || (video
      ? kind!=="youtube" || !account.video
      : !account.ai || (kind==="youtube" && !account.youtube)))) return;
    setBusy(true);
    setError("");
    try {
      const info = ai ? await extract(paste.trim(), lang, video) : null;
      const data = info?.extracted || parseLines(paste);
      if (!data.ingredients.length && !data.steps.length) {
        throw Error(tr(
          "재료나 조리법을 찾지 못했어요. 영상 자막이나 레시피를 직접 붙여넣어 주세요.",
          "材料や手順が見つかりません。字幕やレシピを直接貼り付けてください。",
        ));
      }
      if (
        data.ingredients.length > 100 ||
        data.steps.length > 100 ||
        data.ingredients.some((i: Item) => i.name.length > 150) ||
        data.steps.some((s: string) => s.length > 2000)
      )
        throw Error(
          tr(
            "재료명과 단계 길이를 확인해 주세요. 각 100개까지 입력할 수 있어요.",
            "材料と手順の長さを確認してください。各100件までです。",
          ),
        );
      setForm((f) => ({
        ...f,
        servings: ai ? (data.servings ?? null) : f.servings,
        ingredients: data.ingredients,
        steps: data.steps,
      }));
      setSourceText(info?.sourceText || paste);
      setOrigin(info?.sourceType || "TEXT");
      setSourceUrl(info?.sourceUrl || "");
      setToast(tr("재료와 단계를 확인하고 이름을 붙여 저장해 주세요.", "材料と手順を確認し、名前を付けて保存してください。"));
      setDirty(true);
      setPaste("");
    } catch (e: any) {
      setError(e.message);
    } finally {
      if (ai) await refreshQuota();
      setBusy(false);
    }
  }
  async function signIn(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    setBusy(true);
    setError("");
    const data = new FormData(e.currentTarget);
    try {
      const a = await login(
        String(data.get("email")),
        String(data.get("password")),
        signup ? String(data.get("name")) : undefined,
      );
      setItems([]);
      setAccount(a);
      setToast(tr("내 계정 번호 " + a.id, "アカウント番号 " + a.id));
      switchTab("book");
      setModal("");
    } catch (e: any) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  async function openRecipe(id: string) {
    setBusy(true);
    setError("");
    try {
      const r = await request("/" + id);
      setSelected(r);
      setScaled(null);
      setScaleMode("portion");
      setBase(
        Math.max(
          0,
          r.version.ingredients.findIndex((i: Item) => i.quantity != null),
        ),
      );
      setTarget(
        String(r.version.servings == null ? 2 : r.version.servings + 1),
      );
      setChecked([]);
      setModal("detail");
    } catch (e: any) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  const v = selected?.version;
  function startNew() {
    setPaste("");
    setEditing(false);
    setForm({
      name: "",
      category: "",
      servings: 2,
      ingredients: [{ name: "", quantity: null, unit: "g", note: "" }],
      steps: [""],
      changeNote: "",
    });
    setOrigin("MANUAL");
    setSourceUrl("");
    setSourceText("");
    setError("");
    setDirty(false);
    setModal("editor");
  }
  function startEdit() {
    if (!v) return;
    setPaste("");
    setEditing(!sample);
    setForm({
      name: v.name,
      category: v.category,
      servings: sample && scaled ? scaled.servings : v.servings,
      ingredients: (sample && scaled ? scaled.ingredients : v.ingredients).map(
        (i: Item) => ({ ...i }),
      ),
      steps: [...v.steps],
      changeNote: "",
    });
    setOrigin("MANUAL");
    setSourceUrl(selected?.sourceUrl || "");
    setSourceText(selected?.sourceText || "");
    setError("");
    setDirty(false);
    setModal("editor");
  }
  function close() {
    if (busy) return;
    if (["history", "cook", "delete", "swap"].includes(modal)) {
      setModal("detail");
      setError("");
      return;
    }
    if (modal === "editor" && dirty && !window.confirm(t.nonSaved)) return;
    setError("");
    setModal("");
  }
  function field(key: string, value: any) {
    setForm((f) => ({ ...f, [key]: value }));
    setDirty(true);
  }
  function ingredient(index: number, key: string, value: any) {
    setForm((f) => ({
      ...f,
      ingredients: f.ingredients.map((i, k) =>
        k === index ? { ...i, [key]: value } : i,
      ),
    }));
    setDirty(true);
  }
  async function save(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError("");
    try {
      const payload = editing
        ? { expectedVersionNo: selected!.currentVersionNo, content: form }
        : {
            sourceType: !sourceText.trim() ? "MANUAL"
              : origin === "YOUTUBE" && !sourceUrl.trim() ? "TEXT" : origin,
            sourceUrl: sourceUrl.trim() || null,
            sourceText: sourceText.trim() || null,
            content: form,
          };
      const r = await request(editing ? "/" + selected!.id : "", {
        method: editing ? "PUT" : "POST",
        body: JSON.stringify(payload),
      });
      setSelected(r);
      setScaled(null);
      setScaleMode("portion");
      setBase(
        Math.max(
          0,
          r.version.ingredients.findIndex((i: Item) => i.quantity != null),
        ),
      );
      setTarget(String((r.version.servings || 1) + 1));
      setChecked([]);
      setDirty(false);
      switchTab("mine");
      setModal("detail");
      setToast(editing ? t.updated : t.saved);
      await load();
    } catch (e: any) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  async function calculate(e: React.FormEvent) {
    e.preventDefault();
    if (!selected) return;
    setBusy(true);
    setError("");
    try {
      const r = await request("/" + selected.id + "/scale", {
        method: "POST",
        body: JSON.stringify(
          scaleMode === "portion"
            ? { targetServings: Number(target) }
            : { ingredientIndex: base, targetQuantity: Number(target) },
        ),
      });
      if (r.sourceVersionNo !== selected.currentVersionNo)
        throw Error(
          tr(
            "레시피가 변경됐어요. 다시 열어주세요.",
            "レシピを開き直してください。",
          ),
        );
      setScaled(r);
      setToast(t.scaleDone);
      document
        .querySelector(".ingredient-heading")
        ?.scrollIntoView({ block: "nearest", behavior: "smooth" });
    } catch (e: any) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  async function history() {
    setBusy(true);
    setError("");
    try {
      const r = await request("/" + selected!.id + "/versions");
      setVersions(r);
      setHistoryView(r[0]);
      setModal("history");
    } catch (e: any) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  async function restore() {
    setBusy(true);
    setError("");
    try {
      const r = await request(
        "/" + selected!.id + "/versions/" + historyView.versionNo + "/restore",
        {
          method: "POST",
          body: JSON.stringify({
            expectedVersionNo: selected!.currentVersionNo,
          }),
        },
      );
      setSelected(r);
      setScaled(null);
      setScaleMode("portion");
      setBase(
        Math.max(
          0,
          r.version.ingredients.findIndex((i: Item) => i.quantity != null),
        ),
      );
      setTarget(String((r.version.servings || 1) + 1));
      setChecked([]);
      setModal("detail");
      setToast(t.restored);
      await load();
    } catch (e: any) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  async function remove() {
    setBusy(true);
    setError("");
    try {
      await request("/" + selected!.id, {
        method: "DELETE",
        body: JSON.stringify({ expectedVersionNo: selected!.currentVersionNo }),
      });
      setModal("");
      setSelected(null);
      setToast(t.deleted);
      await load();
    } catch (e: any) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  const closeButton = (
    <button className="icon-button close" aria-label={t.close} onClick={close}>
      <X size={21} />
    </button>
  );
  const errorBanner = error && (
    <div className="error" role="alert">
      <Info size={18} />
      <span>{error}</span>
    </div>
  );
  return (
    <div className="kb">
      <header className="mast">
        <div className="bar">
          <button
            className="logo"
            onClick={() => {
              switchTab("book");
              window.scrollTo({ top: 0, behavior: "smooth" });
            }}
          >
            <img src={new URL("./favicon.svg", import.meta.url).href} width="34" alt="" />
            Kitchen Bridge
          </button>
          <nav>
            {[
              ["book", tr("레시피북", "レシピ帳"), BookOpen],
              ["mine", tr("내 레시피", "マイレシピ"), CookingPot],
              ["star", tr("즐겨찾기", "お気に入り"), Heart],
            ].map(([id, title, Icon]: any) => (
              <button aria-pressed={nav === id} key={id} onClick={() => go(id)}>
                <Icon size={17} />
                {title}
              </button>
            ))}
            <button type="button" aria-haspopup="dialog" disabled={!account}
              onClick={() => {setError("");setModal("pantry")}}>
              <Refrigerator size={17}/>{tr("냉장고", "冷蔵庫")}
            </button>
          </nav>
          <div className="tools">
            <button
              className="lang"
              onClick={changeLang}
              aria-label={t.language}
            >
              <Globe size={18} />
              {lang === "ko" ? "日本語" : "한국어"}
            </button>
            <button
              className="who"
              aria-label={tr("저장 위치와 로그인", "保存先とログイン")}
              onClick={() => {
                setModal("account");
                setError("");
              }}
            >
              <UserRound size={19} />
            </button>
            <button
              className="button primary"
              aria-label={tr("레시피 추가", "レシピ追加")}
              onClick={startNew}
            >
              <Plus size={18} />
              {tr("레시피 추가", "レシピ追加")}
            </button>
          </div>
        </div>
      </header>
      <main className="shell">
        {nav === "book" && (
          <section className="feature">
            <div className="heroPic">
              <img src={dishImage(hero.image)} alt={hero.name} />
            </div>
            <div className="heroText">
              <div className="over">
                <ChefHat size={19} />
                {tr("오늘의 추천", "本日のおすすめ")}
              </div>
              <h1>{hero.name}</h1>
              <p>{hero.description}</p>
              <div className="facts">
                <Clock size={16} />
                {hero.time}
                {t.min}
                <i />
                <Users size={17} />
                {hero.servings}
                {t.serves}
                <i />
                <Leaf size={16} />
                {t.ingredients} {hero.ingredients.length}
                {tr("가지", "品")}
              </div>
              <button
                className="button dark"
                onClick={() => openRecipe(hero.id)}
              >
                <BookOpen size={17} />
                {tr("레시피 보기", "レシピを見る")}
              </button>
            </div>
            <div className="cycle">
              <button
                aria-label={tr("이전 추천", "前のおすすめ")}
                onClick={() => setFeatured((featured + 5) % 6)}
              >
                <ChevronLeft size={19} />
              </button>
              <span>{featured + 1} / 6</span>
              <button
                aria-label={tr("다음 추천", "次のおすすめ")}
                onClick={() => setFeatured((featured + 1) % 6)}
              >
                <ChevronRight size={19} />
              </button>
            </div>
          </section>
        )}
        <section id="collection">
          <div className="heading">
            <h2>
              {nav === "star"
                ? tr("즐겨찾기", "お気に入り")
                : nav === "mine"
                  ? tr("내 레시피", "マイレシピ")
                  : tr("전체 레시피", "すべてのレシピ")}{" "}
              <span>{filtered.length}</span>
            </h2>
            <div className="lookup">
              <Search size={19} />
              <input
                type="search"
                ref={searchRef}
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                aria-label={t.search}
                placeholder={t.search}
              />
            </div>
          </div>
          <div className="filtersBar">
            <div className="chips">
              {["", ...categories].map((c) => (
                <button
                  key={c}
                  aria-pressed={category === c}
                  onClick={() => setCategory(c)}
                >
                  {c || t.all}
                </button>
              ))}
            </div>
            <label className="sorter">
              <select
                value={sort}
                aria-label={tr("정렬", "並び順")}
                onChange={(e) => setSort(e.target.value)}
              >
                <option value="new">{t.recent}</option>
                <option value="name">{t.sortName}</option>
              </select>
              <ChevronDown size={16} />
            </label>
          </div>
          {!modal && errorBanner}
          {loading ? (
            <div className="loading">
              <LoaderCircle className="spin" />
              {t.load}
            </div>
          ) : !filtered.length ? (
            <div className="empty">
              <CookingPot size={36} />
              <h3>
                {query || category
                  ? t.noResults
                  : nav === "mine"
                    ? t.newHint
                    : tr(
                        "하트를 눌러 마음에 드는 요리를 모아 보세요.",
                        "ハートでお気に入りを追加しましょう。",
                      )}
              </h3>
              <button
                className="button outline"
                onClick={() =>
                  query || category
                    ? switchTab(nav)
                    : nav === "mine"
                      ? startNew()
                      : go("book")
                }
              >
                {query || category ? t.clear : nav === "mine" ? t.add : t.back}
              </button>
            </div>
          ) : (
            <div className="tiles">
              {filtered.map((r, k) => (
                <article key={r.id}>
                  <button className="tile" onClick={() => openRecipe(r.id)}>
                    <div className={"cover tone" + (k % 3)}>
                      {r.image === "custom" ? (
                        <CookingPot size={54} strokeWidth={1.3} />
                      ) : (
                        <img
                          src={dishImage(r.image)}
                          loading={k < 3 ? "eager" : "lazy"}
                          alt=""
                        />
                      )}
                      <span>{r.category || t.manual}</span>
                    </div>
                    <h3>{r.name}</h3>
                    <div className="facts">
                      {r.time && (
                        <>
                          <Clock size={15} />
                          {r.time}
                          {t.min}
                          <i />
                        </>
                      )}
                      <Users size={16} />
                      {num(r.servings) || "—"}
                      {t.serves}
                      <i />
                      <Leaf size={15} />
                      {t.ingredients} {r.ingredients.length}
                      {tr("가지", "品")}
                      {r.image === "custom" && (
                        <small>v{r.currentVersionNo}</small>
                      )}
                    </div>
                  </button>
                  <button
                    className="fav"
                    aria-label={tr("즐겨찾기", "お気に入り") + " " + r.name}
                    aria-pressed={starred.includes(r.id)}
                    onClick={() => favorite(r.id)}
                  >
                    <Heart
                      size={18}
                      fill={starred.includes(r.id) ? "currentColor" : "none"}
                    />
                  </button>
                </article>
              ))}
            </div>
          )}
        </section>
        <div className="siteEnd">
          <button
            onClick={() => {
              setModal("account");
              setError("");
            }}
          >
            <UserRound size={16} />
            {storage}
          </button>
          <a
            target="_blank"
            rel="noopener noreferrer"
            href="https://github.com/sangwoo23/kitchen-bridge/tree/deploy-web"
          >
            <FileCode2 size={16} />
            Spring Boot · GitHub
          </a>
        </div>
      </main>
      {account && (modal === "pantry" || modal === "swap") && (
        <Modal close={close} className="pantry-modal">
          <Fridge account={account} lang={lang} closeButton={closeButton}
            refresh={refreshQuota} onBusy={setBusy}
            dish={modal==="swap" && v ? {...v,ingredients:scaled?.ingredients ?? v.ingredients,
              servings:scaled?.servings ?? v.servings} : undefined}
            apply={draft => {startEdit();setForm(draft);setDirty(true)}}/>
        </Modal>
      )}
      {modal === "account" && (
        <Modal close={close} className="account-modal">
          <div className="modal-heading">
            <h2>{tr("내 보관함", "保存先")}</h2>
            {closeButton}
          </div>
          <div className="accountContent">
            {errorBanner}
            <h3>{storage}</h3>
            <p>
              {account?.mode === "browser"
                ? tr(
                    "지금 저장한 레시피는 이 브라우저에만 남아요. 브라우저 데이터를 지우면 사라져요. 로그인 보관함은 별도이며 자동으로 옮겨지지 않아요.",
                    "このブラウザだけに保存されます。サイトデータを消すと失われます。ログイン後の保存先とは別で、自動移行されません。",
                  )
                : tr(
                    "로그인한 계정 전용 보관함입니다.",
                    "ログイン中のアカウント専用です。",
                  )}
            </p>
            <p>
              {tr(
                "즐겨찾기는 이 브라우저에 저장돼요.",
                "お気に入りはこのブラウザに保存されます。",
              )}
            </p>
            {location.hostname === "kitchen-bridge-sw23.onrender.com" && (
              <p className="import-info">
                {tr("포트폴리오 데모라 서버 저장 기간이 한정돼요. 중요한 레시피는 원본을 따로 보관해 주세요.",
                    "デモ用サーバーの保存期間には限りがあります。大切なレシピは原本を手元に残してください。")}
              </p>
            )}
            {account?.mode === "spring" && (
              <div className="access-summary">
                <strong>{tr("내 계정 번호", "アカウント番号")} {account.id}</strong>
                <p>{aiStatus}</p>
                {(account.ai || account.video) && <small>{remaining}</small>}
              </div>
            )}
            {isSpring ? (
              account?.mode === "spring" ? (
                <button
                  className="button dark"
                  onClick={() => location.reload()}
                >
                  {tr("로그아웃", "ログアウト")}
                </button>
              ) : (
                <form onSubmit={signIn}>
                  {signup && (
                    <input
                      name="name"
                      required
                      placeholder={tr("이름", "名前")}
                      maxLength={80}
                    />
                  )}
                  <input
                    type="email"
                    name="email"
                    autoComplete="username"
                    required
                    placeholder={tr("이메일", "メールアドレス")}
                  />
                  <input
                    type="password"
                    name="password"
                    autoComplete={signup ? "new-password" : "current-password"}
                    minLength={8}
                    required
                    placeholder={tr(
                      "비밀번호 8자 이상",
                      "パスワード 8文字以上",
                    )}
                  />
                  <button disabled={busy} className="button primary">
                    {signup
                      ? tr("회원가입", "新規登録")
                      : tr("로그인", "ログイン")}
                  </button>
                  <button
                    type="button"
                    className="button outline"
                    onClick={() => setSignup(!signup)}
                  >
                    {signup
                      ? tr("로그인", "ログイン")
                      : tr("회원가입", "新規登録")}
                  </button>
                </form>
              )
            ) : account?.link ? (
              <a className="button dark" href={account.link} target="_top">
                {account.mode === "cloud"
                  ? tr("로그아웃", "ログアウト")
                  : tr("ChatGPT로 로그인", "ChatGPT でログイン")}
              </a>
            ) : (
              <button
                className="button outline"
                onClick={() => location.reload()}
              >
                {t.retry}
              </button>
            )}
            <p className="tech">
              {isSpring
                ? "Spring Boot · PostgreSQL"
                : tr(
                    "공개 체험판은 Worker와 D1을 사용해요. Java 버전은 GitHub에서 확인할 수 있어요.",
                    "公開版は Worker と D1 で動作します。Java 版は GitHub でご覧いただけます。",
                  )}
            </p>
          </div>
        </Modal>
      )}
      {modal === "cook" && v && (
        <Modal close={close} className="cook-modal">
          <div className="modal-heading">
            <div>
              <span className="over">{v.name}</span>
              <h2>
                {step + 1} / {v.steps.length}
              </h2>
            </div>
            {closeButton}
          </div>
          <div className="cookContent">
            <progress value={step + 1} max={v.steps.length} />
            <p>{v.steps[step]}</p>
            <details>
              <summary>
                {t.ingredients} · {num(scaled?.servings ?? v.servings) || "—"}
                {t.serves}
              </summary>
              {(scaled?.ingredients || v.ingredients).map(
                (i: Item, k: number) => (
                  <div key={k}>
                    {i.name} {num(i.quantity)} {i.unit} {i.note}
                  </div>
                ),
              )}
            </details>
            <div className="form-actions">
              <button
                className="button outline"
                disabled={step === 0}
                onClick={() => setStep(step - 1)}
              >
                {tr("이전", "前へ")}
              </button>
              <button
                className="button dark"
                onClick={() =>
                  step + 1 === v.steps.length
                    ? setModal("detail")
                    : setStep(step + 1)
                }
              >
                {step + 1 === v.steps.length
                  ? tr("완료", "完了")
                  : tr("다음 단계", "次へ")}
              </button>
            </div>
          </div>
        </Modal>
      )}
      {modal === "detail" && selected && v && (
        <Modal close={close} className="detail-modal">
          <div className="detail-banner">
            <button className="back-button" onClick={close}>
              <ChevronLeft size={17} />
              {t.back}
            </button>
            {closeButton}
          </div>
          <div className="detail-content">
            {toast && (
              <div role="status" className="done">
                {toast}
              </div>
            )}
            <div className="detail-heading">
              <div>
                <span className="section-eyebrow">
                  {selected.id.startsWith("seed") ? t.sample : t.own} · v
                  {selected.currentVersionNo}
                </span>
                <h2>{v.name}</h2>
                <div className="detail-meta">
                  <span>{v.category || t.manual}</span>
                  <span>
                    <Users size={14} />
                    {num(v.servings) || "—"}
                    {t.serves}
                  </span>
                  {selected.time && (
                    <span>
                      <Clock size={14} />
                      {selected.time}
                      {t.min}
                    </span>
                  )}
                </div>
              </div>
              <div className="detail-tools">
                {v.steps.length > 0 && (
                  <button
                    className="button primary"
                    onClick={() => {
                      setStep(0);
                      setModal("cook");
                    }}
                  >
                    <CookingPot size={16} />
                    {tr("요리 모드", "調理モード")}
                  </button>
                )}
                <button
                  className="button outline compact"
                  disabled={busy}
                  onClick={startEdit}
                >
                  <PenLine size={15} />
                  {sample ? tr("내 레시피로 복사", "自分用にコピー") : t.edit}
                </button>
                {!sample && (
                  <>
                    <button
                      className="icon-button"
                      aria-label={t.history}
                      disabled={busy}
                      onClick={history}
                    >
                      <History size={19} />
                    </button>
                    <button
                      className="icon-button danger"
                      aria-label={t.delete}
                      onClick={() => {
                        setError("");
                        setModal("delete");
                      }}
                    >
                      <Trash2 size={17} />
                    </button>
                  </>
                )}
              </div>
            </div>
            {errorBanner}
            <div className="detail-columns">
              <div className="detail-left">
                {selected.image !== "custom" && (
                  <div className="detail-photo">
                    <img
                      src={dishImage(selected.image)}
                      alt={v.name}
                    />
                    <small>{t.photo}</small>
                  </div>
                )}
                <form className="scale-box" onSubmit={calculate}>
                  <div className="scale-heading">
                    <SlidersHorizontal size={20} />
                    <h3>{t.scale}</h3>
                  </div>
                  <p>{t.scaleNote}</p>
                  <div className="segmented">
                    <button
                      type="button"
                      className={scaleMode === "portion" ? "selected" : ""}
                      onClick={() => {
                        setScaled(null);
                        setScaleMode("portion");
                        setTarget(String((v.servings || 1) + 1));
                        setError("");
                      }}
                    >
                      {t.portion}
                    </button>
                    <button
                      type="button"
                      className={scaleMode === "weight" ? "selected" : ""}
                      onClick={() => {
                        setScaled(null);
                        setScaleMode("weight");
                        setTarget(
                          String((v.ingredients[base]?.quantity || 1) * 1.5),
                        );
                        setError("");
                      }}
                    >
                      {t.weight}
                    </button>
                  </div>
                  {scaleMode === "weight" && (
                    <label>
                      {t.base}
                      <select
                        value={base}
                        onChange={(e) => {
                          const b = Number(e.target.value);
                          setScaled(null);
                          setBase(b);
                          setTarget(
                            String((v.ingredients[b].quantity || 1) * 1.5),
                          );
                        }}
                      >
                        {v.ingredients.map(
                          (i, k) =>
                            i.quantity != null && (
                              <option key={k} value={k}>
                                {i.name} · {num(i.quantity)} {i.unit}
                              </option>
                            ),
                        )}
                      </select>
                    </label>
                  )}
                  <label>
                    {scaleMode === "portion" ? t.target : t.targetWeight}
                    <div className="portion-input">
                      <button
                        type="button"
                        aria-label="−"
                        onClick={() => {
                          setScaled(null);
                          setTarget(
                            String(
                              Math.max(
                                0.0001,
                                Math.round((Number(target) - 1) * 10000) /
                                  10000,
                              ),
                            ),
                          );
                        }}
                      >
                        <Minus size={16} />
                      </button>
                      <input
                        required
                        aria-label={
                          scaleMode === "portion" ? t.target : t.targetWeight
                        }
                        type="number"
                        min="0.0001"
                        max="999999999999"
                        step="0.0001"
                        value={target}
                        onChange={(e) => {
                          setScaled(null);
                          setTarget(e.target.value);
                        }}
                      />
                      <span>
                        {scaleMode === "portion"
                          ? t.serves
                          : v.ingredients[base]?.unit}
                      </span>
                      <button
                        type="button"
                        aria-label="+"
                        onClick={() => {
                          setScaled(null);
                          setTarget(
                            String(
                              Math.round((Number(target) + 1) * 10000) / 10000,
                            ),
                          );
                        }}
                      >
                        <Plus size={16} />
                      </button>
                    </div>
                  </label>
                  <button
                    className="button dark full"
                    disabled={
                      busy ||
                      (scaleMode === "weight" &&
                        !v.ingredients.some((i) => i.quantity != null))
                    }
                  >
                    {busy ? (
                      <LoaderCircle className="spin" size={16} />
                    ) : (
                      <SlidersHorizontal size={16} />
                    )}{" "}
                    {t.calculate}
                  </button>
                  <small className="scale-footnote">{t.unchanged}</small>
                </form>
                {safeSource(selected.sourceUrl) && (
                  <a
                    className="source-link"
                    href={safeSource(selected.sourceUrl)}
                    target="_blank"
                    rel="noreferrer"
                  >
                    <Link2 size={16} />
                    {t.source}
                    <ArrowUpRight size={14} />
                  </a>
                )}
                {selected.sourceText && (
                  <details className="source-text">
                    <summary>{t.sourceText}</summary>
                    <p>{selected.sourceText}</p>
                  </details>
                )}
              </div>
              <div className="detail-right">
                <div className="ingredient-heading">
                  <h3>
                    <Leaf size={19} />
                    {t.ingredients}
                  </h3>
                  <span>
                    {num(scaled?.servings ?? v.servings) || "—"}
                    {t.serves}
                  </span>
                </div>
                {scaled && (
                  <div className="preview-note">
                    <div>
                      <CheckCircle2 size={15} />
                      {t.preview} ×{num(scaled.factor)}
                    </div>
                    <button onClick={() => setScaled(null)}>
                      <RotateCcw size={12} />
                      {t.reset}
                    </button>
                  </div>
                )}
                {v.ingredients.length>0 && <button type="button" className="swap-open"
                  disabled={busy} onClick={() => {setError("");setModal("swap")}}>
                  <ArrowLeftRight size={17}/>{tr("냉장고 재료로 바꾸기","冷蔵庫の食材で置き換え")}
                </button>}
                <ul className="ingredient-list">
                  {(scaled?.ingredients || v.ingredients).map(
                    (i: Item, k: number) => (
                      <li key={k}>
                        <button
                          aria-label={i.name}
                          aria-pressed={checked.includes(k)}
                          onClick={() =>
                            setChecked((s) =>
                              s.includes(k)
                                ? s.filter((n) => n !== k)
                                : [...s, k],
                            )
                          }
                          className={
                            checked.includes(k)
                              ? "ingredient-check checked"
                              : "ingredient-check"
                          }
                        >
                          {checked.includes(k) && <Check size={12} />}
                        </button>
                        <span className={checked.includes(k) ? "crossed" : ""}>
                          {i.name}
                          {i.note && <small>{i.note}</small>}
                        </span>
                        <strong
                          className={
                            scaled && i.quantity != null
                              ? "quantity-scaled"
                              : ""
                          }
                        >
                          {i.quantity == null
                            ? i.note
                              ? "—"
                              : t.unknown
                            : num(i.quantity) + " " + (i.unit || "")}
                        </strong>
                      </li>
                    ),
                  )}
                </ul>
                <h3 className="steps-heading">
                  <Utensils size={18} />
                  {t.steps}
                </h3>
                <ol className="steps-list">
                  {v.steps.map((s, k) => (
                    <li key={k}>
                      <span>{String(k + 1).padStart(2, "0")}</span>
                      <p>{s}</p>
                    </li>
                  ))}
                </ol>
                <div className="recipe-bottom-note">
                  <BookOpen size={15} />
                  {t.original}
                </div>
              </div>
            </div>
          </div>
        </Modal>
      )}
      {modal === "editor" && (
        <Modal close={close} className="editor-modal">
          <div className="modal-heading">
            <div>
              <h2>{editing ? t.editTitle : t.newTitle}</h2>
              <p>{t.formHint}</p>
            </div>
            {closeButton}
          </div>
          <form ref={formRef} className="editor-form" onSubmit={save}>
            {errorBanner}
            <small className="where">
              <UserRound size={15} />
              {storage}
            </small>
            {form.changeNote?.includes(" → ") && <p className="pantry-hint">
              {form.changeNote} · {tr("조리법에 남은 원래 재료명과 분량을 확인하고 저장하세요.","手順に残った元の食材名と分量を確認してから保存してください。")}
            </p>}
            {!editing && !form.changeNote && (
              <details className="paste" open={account?.ai || account?.video || undefined}>
                <summary>
                  {account?.youtube || account?.video
                    ? tr("YouTube 링크나 텍스트로 가져오기", "YouTubeのリンク・テキストから取り込む")
                    : tr("재료와 조리법을 한 번에 붙여넣기", "材料と手順をまとめて入力")}
                </summary>
                <p>
                  {tr("재료는 한 줄에 하나씩, 조리 단계는 1. 부터 적어 주세요. 적용하면 아래 재료와 단계가 바뀌어요.",
                      "材料は1行に1つ、手順は 1. から始めます。反映すると下の材料と手順が置き換わります。")}
                </p>
                {(account?.youtube || account?.video) && (
                  <p className="import-info">
                    {account?.video ? tr("YouTube 링크를 붙여 넣으세요. 15분 이내 공개 영상은 음성·화면을 분석할 수 있어요. 긴 영상은 설명란을 이용해 주세요.",
                      "YouTubeのリンクを貼り付けてください。15分以内の公開動画は映像と音声を分析できます。長い動画は概要欄をご利用ください。")
                      : tr("링크를 붙여 넣으면 공개 설명란에서 레시피를 찾아요.", "リンクを貼り付けると公開の概要欄からレシピを探せます。")}
                  </p>
                )}
                <textarea
                  maxLength={30000}
                  disabled={busy}
                  rows={4}
                  aria-label={tr("가져올 레시피", "取り込むレシピ")}
                  value={paste}
                  onChange={(e) => {
                    setPaste(e.target.value);
                    setDirty(true);
                  }}
                  placeholder={tr("파스타 180g\n마늘 2쪽\n1. 면을 삶아요.", "パスタ 180g\nにんにく 2片\n1. パスタをゆでます。")}
                />
                {kind === "invalid" ? (
                  <p className="import-warn" role="alert">{tr("공개 YouTube 영상 링크 하나 또는 레시피 원문을 넣어 주세요.", "公開YouTube動画のリンク1つかレシピ本文を入力してください。")}</p>
                ) : kind === "youtube" && !account?.youtube && !account?.video ? (
                  <p className="import-warn" role="status">{tr("이 보관함에서는 영상 링크를 불러올 수 없어요. 설명란의 레시피를 복사해 붙여넣어 주세요.", "この保存先では動画のリンクを取り込めません。概要欄のレシピを貼り付けてください。")}</p>
                ) : account?.ai && textTooLong ? (
                  <p className="import-warn">{tr("AI 추출을 하려면 내용을 24,000바이트까지 줄여 주세요.", "AI抽出には24,000バイト以内のテキストを入力してください。")}</p>
                ) : null}
                <div className="paste-actions">
                  {kind !== "youtube" && (
                    <button type="button" disabled={busy || kind !== "text"} onClick={() => importText()} className="button outline">
                      {tr("줄별로 적용", "行ごとに反映")}
                    </button>
                  )}
                  {kind === "youtube" && account?.video && (
                    <button type="button" className="button primary" disabled={busy || !account.remaining}
                      onClick={() => importText(true,true)}>
                      <Clapperboard size={17}/>{tr("영상·음성 분석", "映像・音声を分析")}
                    </button>
                  )}
                  {account?.ai && (
                    <button type="button" className="button dark"
                      disabled={busy || !account.remaining || textTooLong || !(kind === "text" || (kind === "youtube" && account.youtube))}
                      onClick={() => importText(true)}>
                      {busy ? tr("처리 중…","処理中…") : kind === "youtube" ? tr("설명란에서 AI 추출", "概要欄からAI抽出") : tr("텍스트에서 AI 추출", "テキストからAI抽出")}
                    </button>
                  )}
                </div>
                {(account?.ai || account?.video) && (
                  <p className="import-info" role="status">
                    {busy ? tr("처리 중이에요. 이 창을 열어 두세요.", "処理中です。この画面でお待ちください。") : remaining}<br/>
                    {kind==="youtube" && account?.video && <>{tr("영상·음성 분석은 공개 링크를 Google Gemini에 보내요. 무료 요청과 응답은 검토·학습에 사용될 수 있어요.",
                      "動画分析では公開リンクをGoogle Geminiに送信します。無料枠の入出力はレビュー・学習に使われる場合があります。")}<br/></>}
                    {tr("텍스트·설명란 AI 추출은 원문을 OpenAI로 보내고 사용료가 발생할 수 있어요. 줄별 적용은 무료예요.",
                        "テキスト・概要欄のAI抽出では原文をOpenAIに送信し、料金がかかる場合があります。行ごとの反映は無料です。")}
                  </p>
                )}
              </details>
            )}
            <label>
              {t.name} <span className="required">*</span>
              <input
                required
                maxLength={150}
                autoFocus
                placeholder={t.namePlaceholder}
                value={form.name}
                onChange={(e) => field("name", e.target.value)}
              />
            </label>
            <div className="form-two">
              <label>
                {t.category}
                <input
                  maxLength={80}
                  list="categories"
                  placeholder={t.categoryPlaceholder}
                  value={form.category}
                  onChange={(e) => field("category", e.target.value)}
                />
                <datalist id="categories">
                  {categories.map((c) => (
                    <option key={c} value={c} />
                  ))}
                </datalist>
              </label>
              <label>
                {t.originalPortion}
                <input
                  type="number"
                  min="0.0001"
                  max="999999999999"
                  step="0.0001"
                  value={form.servings ?? ""}
                  onChange={(e) =>
                    field(
                      "servings",
                      e.target.value === "" ? null : Number(e.target.value),
                    )
                  }
                />
              </label>
            </div>
            <div className="form-section-title">
              <h3>
                {t.ingredients}
                <span>{form.ingredients.length}</span>
              </h3>
              <span>
                {lang === "ko"
                  ? "수량이 없으면 비워두세요."
                  : "数量がない場合は空欄に。"}
              </span>
            </div>
            <div className="ingredient-editor">
              {form.ingredients.map((i, k) => (
                <div className="ingredient-row" key={k}>
                  <input
                    required
                    maxLength={150}
                    aria-label={t.ingredientName + " " + (k + 1)}
                    placeholder={t.ingredientName}
                    value={i.name}
                    onChange={(e) => ingredient(k, "name", e.target.value)}
                  />
                  <input
                    aria-label={t.quantity + " " + (k + 1)}
                    placeholder={t.quantity}
                    type="number"
                    min="0.0001"
                    max="999999999999"
                    step="0.0001"
                    value={i.quantity ?? ""}
                    onChange={(e) =>
                      ingredient(
                        k,
                        "quantity",
                        e.target.value === "" ? null : Number(e.target.value),
                      )
                    }
                  />
                  <input
                    aria-label={t.unit + " " + (k + 1)}
                    placeholder={t.unit}
                    maxLength={40}
                    value={i.unit ?? ""}
                    onChange={(e) => ingredient(k, "unit", e.target.value)}
                  />
                  <input
                    aria-label={t.note + " " + (k + 1)}
                    placeholder={t.note}
                    maxLength={500}
                    value={i.note ?? ""}
                    onChange={(e) => ingredient(k, "note", e.target.value)}
                  />
                  <button
                    type="button"
                    className="icon-button danger"
                    aria-label={t.addRemove + " " + (k + 1)}
                    onClick={() =>
                      field(
                        "ingredients",
                        form.ingredients.filter((_, n) => n !== k),
                      )
                    }
                  >
                    <X size={16} />
                  </button>
                </div>
              ))}
            </div>
            <button
              type="button"
              className="add-row"
              disabled={form.ingredients.length >= 100}
              onClick={() =>
                field("ingredients", [
                  ...form.ingredients,
                  { name: "", quantity: null, unit: "g", note: "" },
                ])
              }
            >
              <Plus size={15} />
              {t.addIngredient}
            </button>
            <div className="form-section-title">
              <h3>
                {t.steps}
                <span>{form.steps.length}</span>
              </h3>
            </div>
            {form.steps.map((s, k) => (
              <div className="step-editor" key={k}>
                <span>{String(k + 1).padStart(2, "0")}</span>
                <textarea
                  required
                  maxLength={2000}
                  aria-label={t.steps + " " + (k + 1)}
                  placeholder={t.stepPlaceholder}
                  rows={2}
                  value={s}
                  onChange={(e) =>
                    field(
                      "steps",
                      form.steps.map((v, n) => (n === k ? e.target.value : v)),
                    )
                  }
                />
                <button
                  className="icon-button danger"
                  type="button"
                  aria-label={t.stepRemove + " " + (k + 1)}
                  onClick={() =>
                    field(
                      "steps",
                      form.steps.filter((_, n) => n !== k),
                    )
                  }
                >
                  <X size={16} />
                </button>
              </div>
            ))}
            <button
              type="button"
              className="add-row"
              disabled={form.steps.length >= 100}
              onClick={() => field("steps", [...form.steps, ""])}
            >
              <Plus size={15} />
              {t.addStep}
            </button>
            {editing ? (
              <label className="bottom-field">
                {t.changeNote}
                <input
                  maxLength={500}
                  value={form.changeNote || ""}
                  onChange={(e) => field("changeNote", e.target.value)}
                />
              </label>
            ) : (
              <details className="source-fields">
                <summary>
                  <Link2 size={15} />
                  {t.source}
                </summary>
                <label>
                  {t.sourceUrl}
                  <input
                    type="url"
                    maxLength={2048}
                    placeholder="https://…"
                    value={sourceUrl}
                    onChange={(e) => {
                      setSourceUrl(e.target.value);
                      setDirty(true);
                    }}
                  />
                </label>
                <label>
                  {t.sourceText}
                  <textarea
                    maxLength={30000}
                    rows={3}
                    value={sourceText}
                    onChange={(e) => {
                      setSourceText(e.target.value);
                      setDirty(true);
                    }}
                  />
                </label>
                <small>{t.sourceHint}</small>
              </details>
            )}
            <div className="form-actions">
              <button
                className="button outline"
                type="button"
                disabled={busy}
                onClick={close}
              >
                {t.cancel}
              </button>
              <button className="button primary" disabled={busy || !account}>
                {busy ? (
                  <LoaderCircle className="spin" size={17} />
                ) : (
                  <Check size={17} />
                )}{" "}
                {busy ? t.saving : t.save}
              </button>
            </div>
          </form>
        </Modal>
      )}
      {modal === "history" && selected && (
        <Modal close={close} className="history-modal">
          <div className="modal-heading">
            <div>
              <span className="section-eyebrow">RECIPE TIMELINE</span>
              <h2>{t.history}</h2>
              <p>{t.historyHint}</p>
            </div>
            {closeButton}
          </div>
          <div className="history-content">
            {errorBanner}
            <div className="history-tabs">
              {versions.map((v) => (
                <button
                  key={v.versionNo}
                  className={
                    historyView?.versionNo === v.versionNo ? "selected" : ""
                  }
                  onClick={() => setHistoryView(v)}
                >
                  <span>v{v.versionNo}</span>
                  {v.versionNo === selected.currentVersionNo && (
                    <small>{t.current}</small>
                  )}
                  <time>{new Date(v.createdAt).toLocaleDateString(lang)}</time>
                </button>
              ))}
            </div>
            {historyView && (
              <div className="history-preview">
                <h3>{historyView.name}</h3>
                <p>{historyView.changeNote || "—"}</p>
                <span className="muted">
                  {num(historyView.servings)}
                  {t.serves}
                </span>
                <ul>
                  {historyView.ingredients.map((i: Item, k: number) => (
                    <li key={k}>
                      <span>{i.name}</span>
                      <strong>
                        {i.quantity == null
                          ? i.note || "—"
                          : num(i.quantity) + " " + (i.unit || "")}
                      </strong>
                    </li>
                  ))}
                </ul>
                <ol>
                  {historyView.steps.map((s: string, k: number) => (
                    <li key={k}>{s}</li>
                  ))}
                </ol>
                <button
                  className="button primary"
                  disabled={
                    busy || historyView.versionNo === selected.currentVersionNo
                  }
                  onClick={restore}
                >
                  <RotateCcw size={16} />
                  {t.restore}
                </button>
              </div>
            )}
          </div>
        </Modal>
      )}
      {modal === "delete" && (
        <Modal close={close} className="confirm-modal">
          <div className="confirm-icon">
            <Trash2 size={27} />
          </div>
          <h2>{t.deleteTitle}</h2>
          <p>{selected?.version?.name}</p>
          <p className="muted">{t.deleteHint}</p>
          {errorBanner}
          <div className="form-actions">
            <button
              className="button outline"
              disabled={busy}
              onClick={() => setModal("detail")}
            >
              {t.cancel}
            </button>
            <button
              className="button delete-button"
              disabled={busy}
              onClick={remove}
            >
              {busy ? (
                <LoaderCircle className="spin" size={16} />
              ) : (
                <Trash2 size={16} />
              )}{" "}
              {t.confirmDelete}
            </button>
          </div>
        </Modal>
      )}
      {toast && (
        <div className="toast" role="status">
          <CheckCircle2 size={19} />
          {toast}
        </div>
      )}
      {busy && !modal && (
        <div className="busy-indicator" role="status">
          <LoaderCircle size={18} className="spin" />
          {t.load}
        </div>
      )}
    </div>
  );
}
