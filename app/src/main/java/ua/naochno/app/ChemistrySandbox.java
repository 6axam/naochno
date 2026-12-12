package ua.naochno.app;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Chemistry workspace and searchable library. */
final class ChemistrySandbox extends FrameLayout {
    private static final int BG = Color.rgb(253, 241, 238), INK = Color.rgb(39, 43, 57),
            MUTED = Color.rgb(119, 125, 143), ROSE = Color.rgb(248, 207, 199),
            ACCENT = Color.rgb(162, 102, 94);
    private static final String ASSEMBLY_DESCRIPTION =
            "Усі об’єкти на полі буде об’єднано в умовну модель. Це не хімічна реакція.";
    private static final String[] TAB_NAMES = {"Елементи", "Речовини"};
    private static final String[][] ELEMENTS = {
            {"H", "Гідроген"}, {"O", "Оксиген"}, {"C", "Карбон"}, {"N", "Нітроген"},
            {"S", "Сульфур"}, {"Na", "Натрій"}, {"Mg", "Магній"}, {"Al", "Алюміній"},
            {"Fe", "Ферум"}, {"Cu", "Купрум"}, {"Cl", "Хлор"}, {"Ca", "Кальцій"},
            {"Zn", "Цинк"}, {"Ag", "Аргентум"}
    };
    private final ChemistryDatabase database = ChemistryDatabase.get();
    private final List<LibraryEntry> elements = new ArrayList<>(), substances = new ArrayList<>();
    private final FrameLayout drawer;
    private final TextView[] tabs = new TextView[TAB_NAMES.length];
    private final View toggle;
    private final MoleculeField field;
    private final EditText search;
    private final ListView list;
    private final LibraryAdapter adapter = new LibraryAdapter();
    private boolean open;
    private int selectedTab;

    ChemistrySandbox(Context context, Runnable exit) {
        super(context);
        setBackgroundColor(BG);
        setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(0, insets.getSystemWindowInsetTop(), 0, 0);
            return insets;
        });
        for (String[] element : ELEMENTS) {
            elements.add(new LibraryEntry(element[0], element[1], "", null));
        }
        for (ChemistryDatabase.Substance substance : database.substances) {
            substances.add(new LibraryEntry(displayFormula(substance.formula), substance.nameUk,
                    categoryName(substance.category), substance));
        }

        LinearLayout base = new LinearLayout(context);
        base.setOrientation(LinearLayout.VERTICAL);
        base.setPadding(dp(16), dp(13), dp(16), dp(12));
        addView(base, new LayoutParams(-1, -1));

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        base.addView(header, new LinearLayout.LayoutParams(-1, dp(48)));
        field = new MoleculeField(context);
        TextView back = button("‹", 45, ROSE);
        back.setContentDescription("Назад до вибору предмета");
        back.setOnClickListener(v -> exit.run());
        LinearLayout.LayoutParams backParams = new LinearLayout.LayoutParams(dp(48), -1);
        backParams.leftMargin = dp(6);
        header.addView(back, backParams);
        toggle = button("⌕  Каталог об’єктів", 14, ROSE);
        toggle.setContentDescription("Відкрити каталог об’єктів");
        toggle.setOnClickListener(v -> setPanelOpen(!open, true));
        LinearLayout.LayoutParams catalogParams = new LinearLayout.LayoutParams(-2, -1);
        catalogParams.leftMargin = dp(6);
        header.addView(toggle, catalogParams);
        TextView title = text("Хімічна пісочниця", 19, INK, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, -2, 1);
        titleParams.leftMargin = dp(10);
        header.addView(title, titleParams);
        addHeaderAction(header, "Реакція", ROSE, () -> {
            closePanel();
            field.runReaction();
        });
        addHeaderAction(header, "Утворити речовину", ROSE, this::showAssembly);

        field.setBackground(shape(Color.WHITE, 20));
        field.setOnDragListener((v, event) -> receiveDrop(event));
        LinearLayout.LayoutParams fieldParams = new LinearLayout.LayoutParams(-1, 0, 1);
        fieldParams.topMargin = dp(10);
        base.addView(field, fieldParams);

        drawer = new FrameLayout(context);
        drawer.setVisibility(View.INVISIBLE);
        drawer.setBackground(shape(Color.rgb(246, 242, 240), 20));
        drawer.setElevation(dp(8));
        int width = Math.min(dp(380), (int) (getResources().getDisplayMetrics().widthPixels * .55f));
        LayoutParams drawerParams = new LayoutParams(width, -1, Gravity.LEFT | Gravity.TOP);
        drawerParams.topMargin = dp(71);
        drawerParams.leftMargin = dp(16);
        drawerParams.bottomMargin = dp(12);
        addView(drawer, drawerParams);
        LinearLayout panel = new LinearLayout(context);
        panel.setPadding(dp(10), dp(8), dp(10), dp(8));
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setClickable(true);
        drawer.addView(panel, new LayoutParams(-1, -1));

        LinearLayout tabRow = new LinearLayout(context);
        panel.addView(tabRow, new LinearLayout.LayoutParams(-1, dp(44)));
        for (int i = 0; i < tabs.length; i++) {
            final int tab = i;
            tabs[i] = button(TAB_NAMES[i], 14, Color.TRANSPARENT);
            tabs[i].setOnClickListener(v -> showTab(tab));
            tabRow.addView(tabs[i], new LinearLayout.LayoutParams(0, -1, 1));
        }
        search = new EditText(context);
        search.setSingleLine(true);
        search.setTextSize(14);
        search.setPadding(dp(10), 0, dp(10), 0);
        search.setBackground(shape(Color.WHITE, 12));
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            hideKeyboard();
            return true;
        });
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, dp(42));
        searchParams.topMargin = dp(6);
        panel.addView(search, searchParams);

        FrameLayout results = new FrameLayout(context);
        LinearLayout.LayoutParams resultParams = new LinearLayout.LayoutParams(-1, 0, 1);
        resultParams.topMargin = dp(6);
        panel.addView(results, resultParams);
        list = new ListView(context);
        list.setDivider(null);
        list.setDrawSelectorOnTop(true);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, row, position, id) -> addEntry(adapter.getItem(position)));
        list.setOnItemLongClickListener((parent, row, position, id) ->
                startEntryDrag(row, adapter.getItem(position)));
        results.addView(list, new LayoutParams(-1, -1));
        TextView empty = text("Нічого не знайдено", 14, MUTED, false);
        empty.setGravity(Gravity.CENTER);
        results.addView(empty, new LayoutParams(-1, -1));
        list.setEmptyView(empty);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterEntries();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        showTab(0);
    }

    private void showTab(int tab) {
        selectedTab = tab;
        for (int i = 0; i < tabs.length; i++) {
            boolean selected = i == tab;
            tabs[i].setSelected(selected);
            tabs[i].setBackground(shape(selected ? Color.WHITE : Color.TRANSPARENT, 14));
            tabs[i].setTextColor(selected ? ACCENT : INK);
        }
        search.setHint(tab == 0 ? "Назва або символ" : "Назва, формула, категорія");
        filterEntries();
    }

    private void filterEntries() {
        String[] terms = searchKey(search.getText().toString()).trim().split("\\s+");
        adapter.entries.clear();
        for (LibraryEntry entry : selectedTab == 0 ? elements : substances) {
            if (entry.matches(terms)) adapter.entries.add(entry);
        }
        adapter.notifyDataSetChanged();
        list.setSelection(0);
    }

    private void addEntry(LibraryEntry entry) {
        if (entry.substance == null) field.add(entry.formula, entry.name);
        else field.add(entry.substance);
        closePanel();
    }

    @SuppressWarnings("deprecation")
    private boolean startEntryDrag(View row, LibraryEntry entry) {
        ClipData clip = ClipData.newPlainText(entry.name, entry.formula);
        View.DragShadowBuilder shadow = new View.DragShadowBuilder(((LibraryRow) row).card);
        boolean started = Build.VERSION.SDK_INT >= 24
                ? row.startDragAndDrop(clip, shadow, entry, 0)
                : row.startDrag(clip, shadow, entry, 0);
        if (started) setPanelOpen(false, false);
        return started;
    }

    private boolean receiveDrop(DragEvent event) {
        if (!(event.getLocalState() instanceof LibraryEntry)) return false;
        if (event.getAction() == DragEvent.ACTION_DROP) {
            LibraryEntry entry = (LibraryEntry) event.getLocalState();
            if (entry.substance == null) {
                field.addAt(entry.formula, entry.name, event.getX(), event.getY());
            } else {
                field.addAt(entry.substance, event.getX(), event.getY());
            }
        }
        return true;
    }

    private void showAssembly() {
        closePanel();
        Map<String, Integer> atoms = field.assemblyComposition();
        if (atoms.isEmpty()) {
            showMessage("Додайте на поле об’єкти для віртуальної збірки");
            return;
        }
        List<ChemistryDatabase.Substance> matches = database.matchComposition(atoms);
        if (matches.isEmpty()) {
            showMessage("У каталозі немає речовини з таким складом атомів");
            return;
        }
        AlertDialog.Builder dialog = new AlertDialog.Builder(getContext())
                .setTitle("Віртуальна збірка")
                .setNegativeButton("Скасувати", null);
        if (matches.size() == 1) {
            ChemistryDatabase.Substance substance = matches.get(0);
            dialog.setMessage(ASSEMBLY_DESCRIPTION + "\n\n" + assemblyLabel(substance))
                    .setPositiveButton("Зібрати", (choice, which) -> assemble(substance))
                    .show();
            return;
        }
        String[] labels = new String[matches.size()];
        for (int i = 0; i < matches.size(); i++) {
            labels[i] = assemblyLabel(matches.get(i));
        }
        AlertDialog choices = dialog.setItems(labels, (choice, position) ->
                assemble(matches.get(position - 1))).create();
        TextView explanation = text(ASSEMBLY_DESCRIPTION, 14, INK, false);
        explanation.setPadding(dp(24), dp(8), dp(24), dp(10));
        choices.getListView().addHeaderView(explanation, null, false);
        choices.show();
    }

    private static String assemblyLabel(ChemistryDatabase.Substance substance) {
        return substance.nameUk + " · " + displayFormula(substance.formula);
    }

    private void assemble(ChemistryDatabase.Substance substance) {
        if (field.assemble(substance)) showMessage("Віртуальна збірка · " + substance.nameUk);
        else showMessage("Не вдалося зібрати речовину. Перевірте склад атомів");
    }

    boolean closePanel() {
        if (!open) return false;
        setPanelOpen(false, true);
        return true;
    }

    private void setPanelOpen(boolean show, boolean animate) {
        if (open == show) return;
        open = show;
        drawer.animate().cancel();
        toggle.setContentDescription(show ? "Закрити каталог" : "Відкрити каталог");
        if (show) {
            drawer.setTranslationX(-drawer.getLayoutParams().width);
            drawer.setVisibility(View.VISIBLE);
            drawer.animate().translationX(0).setDuration(210).start();
        } else {
            hideKeyboard();
            search.clearFocus();
            if (animate) {
                drawer.animate().translationX(-drawer.getWidth()).setDuration(170)
                        .withEndAction(() -> drawer.setVisibility(View.INVISIBLE)).start();
            } else {
                drawer.setVisibility(View.INVISIBLE);
            }
        }
    }

    private void hideKeyboard() {
        InputMethodManager keyboard = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    private void showMessage(String message) {
        Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
    }

    private void addHeaderAction(LinearLayout header, String label, int color, Runnable action) {
        TextView control = button(label, 12, color);
        control.setPadding(dp(10), 0, dp(10), 0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -1);
        params.leftMargin = dp(6);
        header.addView(control, params);
        control.setOnClickListener(v -> action.run());
    }

    private int dp(float value) {
        return (int) (getResources().getDisplayMetrics().density * value + .5f);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        view.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return view;
    }

    private TextView button(String value, float size, int color) {
        TextView view = text(value, size, INK, true);
        view.setGravity(Gravity.CENTER);
        view.setBackground(shape(color, 14));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private static String searchKey(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replace('’', '\'').replace('ʼ', '\'').replace('⋅', '·');
    }

    private static String displayFormula(String formula) {
        StringBuilder display = new StringBuilder(formula.length());
        boolean afterElement = false;
        for (int i = 0; i < formula.length(); i++) {
            char value = formula.charAt(i);
            if (value == '·') afterElement = false;
            if (Character.isLetter(value)) afterElement = true;
            display.append(afterElement && value >= '0' && value <= '9'
                    ? "₀₁₂₃₄₅₆₇₈₉".charAt(value - '0') : value);
        }
        return display.toString();
    }

    private static String categoryName(String category) {
        switch (category) {
            case "organic": return "Органічні сполуки";
            case "oxide": return "Оксиди";
            case "hydrocarbon": return "Вуглеводні";
            case "binary": return "Бінарні сполуки";
            case "acid": return "Кислоти";
            case "simple": return "Прості речовини";
            case "chloride": return "Хлориди";
            case "nitrate": return "Нітрати";
            case "carbonate": return "Карбонати";
            case "sulfide": return "Сульфіди";
            case "sulfate": return "Сульфати";
            case "hydrate": return "Кристалогідрати";
            case "sulfite": return "Сульфіти";
            case "oxychlorine": return "Оксигеновмісні сполуки Хлору";
            case "hydroxide": return "Гідроксиди";
            case "organochlorine": return "Хлороорганічні сполуки";
            default: return category;
        }
    }

    private static final class LibraryEntry {
        final String formula, name, category, searchText;
        final ChemistryDatabase.Substance substance;

        LibraryEntry(String formula, String name, String category, ChemistryDatabase.Substance substance) {
            this.formula = formula;
            this.name = name;
            this.category = category;
            this.substance = substance;
            String categoryCode = substance == null ? "" : substance.category;
            searchText = searchKey(formula + " " + name + " " + category + " " + categoryCode);
        }

        boolean matches(String[] terms) {
            for (String term : terms) {
                if (!searchText.contains(term)) return false;
            }
            return true;
        }
    }

    private final class LibraryAdapter extends BaseAdapter {
        final List<LibraryEntry> entries = new ArrayList<>();

        @Override public int getCount() { return entries.size(); }
        @Override public LibraryEntry getItem(int position) { return entries.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            LibraryRow row = convertView == null ? new LibraryRow() : (LibraryRow) convertView;
            row.bind(getItem(position));
            return row;
        }
    }

    private final class LibraryRow extends FrameLayout {
        final LinearLayout card;
        final TextView formula, name, category;

        LibraryRow() {
            super(ChemistrySandbox.this.getContext());
            setPadding(0, 0, 0, dp(5));
            card = new LinearLayout(getContext());
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setMinimumHeight(dp(52));
            card.setPadding(dp(8), dp(7), dp(8), dp(7));
            card.setBackground(shape(Color.WHITE, 13));
            addView(card, new LayoutParams(-1, -2));
            formula = text("", 16, ACCENT, true);
            formula.setGravity(Gravity.CENTER);
            card.addView(formula, new LinearLayout.LayoutParams(dp(94), -2));
            LinearLayout labels = new LinearLayout(getContext());
            labels.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, -2, 1);
            labelParams.leftMargin = dp(6);
            card.addView(labels, labelParams);
            name = text("", 14, INK, true);
            labels.addView(name, new LinearLayout.LayoutParams(-1, -2));
            category = text("", 11, MUTED, false);
            LinearLayout.LayoutParams categoryParams = new LinearLayout.LayoutParams(-1, -2);
            categoryParams.topMargin = dp(4);
            labels.addView(category, categoryParams);
        }

        void bind(LibraryEntry entry) {
            formula.setText(entry.formula);
            name.setText(entry.name);
            category.setText(entry.category);
            category.setVisibility(entry.category.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    private static final class SearchButton extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        SearchButton(Context context) {
            super(context);
            setClickable(true);
            setFocusable(true);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float scale = Math.min(getWidth(), getHeight()) / 48f;
            float x = getWidth() / 2f - 2 * scale, y = getHeight() / 2f - 2 * scale;
            paint.setColor(INK);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.4f * scale);
            paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawCircle(x, y, 7 * scale, paint);
            canvas.drawLine(x + 5 * scale, y + 5 * scale, x + 11 * scale, y + 11 * scale, paint);
        }
    }
}
