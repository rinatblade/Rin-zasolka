package kz.rin.zasolka;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Rin-zasolka: калькулятор засолки.
 * Соль: 2% от веса продукта (нитритная, поваренная или 50/50), сахар: 1%.
 */
public class MainActivity extends Activity {

    // ------------------------------------------------------------ константы

    private static final Locale RU = Locale.forLanguageTag("ru-RU");

    private static final int SALT_NITRITE = 0;
    private static final int SALT_TABLE = 1;
    private static final int SALT_MIX = 2;

    private static final double SALT_PERCENT = 0.02;
    private static final double SUGAR_PERCENT = 0.01;

    private static final String[] PRODUCTS = {"Мясо", "Рыба", "Сало"};

    private static final String[] SPICES = {"Перец чёрный", "Чеснок", "Кориандр"};

    /**
     * Ориентиры по рецептам, % от веса продукта: перец, чеснок, кориандр.
     * Мясо (буженина): перец и кориандр около 1 ч. л. на 1 кг (~0,2%), чеснок 5-6 зубчиков (~2,5%).
     * Сало: перец около 2%, чеснок 2-3% (пол-головки на 1 кг и больше).
     * Рыба: перец и кориандр совсем немного, чеснок необязателен (значения подобраны мягкими).
     */
    private static final double[][] SPICE_DEFAULT = {
            {0.2, 2.5, 0.2},
            {0.2, 1.0, 0.1},
            {2.0, 2.5, 0.2}
    };

    /** Кандидаты в шрифты: файл в assets/fonts. Берутся первые 10 найденных. */
    private static final String[] FONT_FILES = {
            "Lobster-Regular.ttf",
            "Pacifico-Regular.ttf",
            "MarckScript-Regular.ttf",
            "RussoOne-Regular.ttf",
            "BadScript-Regular.ttf",
            "Philosopher-Regular.ttf",
            "YesevaOne-Regular.ttf",
            "Oranienbaum-Regular.ttf",
            "TenorSans-Regular.ttf",
            "Marmelad-Regular.ttf",
            "Underdog-Regular.ttf",
            "Kurale-Regular.ttf",
            "Alice-Regular.ttf",
            "MontserratAlternates-Medium.ttf",
            "RubikMonoOne-Regular.ttf",
            "PressStart2P-Regular.ttf",
            "Neucha-Regular.ttf",
            "RuslanDisplay-Regular.ttf"
    };
    private static final int MAX_FONTS = 10;

    private static final class Th {
        final String name;
        final int texture;
        final int base;
        final int card;
        final int stroke;
        final int text;
        final int dim;
        final int accent;
        final int onAccent;

        Th(String name, int texture, int base, int card, int stroke,
           int text, int dim, int accent, int onAccent) {
            this.name = name;
            this.texture = texture;
            this.base = base;
            this.card = card;
            this.stroke = stroke;
            this.text = text;
            this.dim = dim;
            this.accent = accent;
            this.onAccent = onAccent;
        }
    }

    private static final Th[] THEMES = {
            new Th("Карбон", TextureDrawable.CARBON, 0xFF101012, 0xB80B0B0D, 0x33FFFFFF,
                    0xFFF1F1F1, 0xFF9A9AA2, 0xFFFFA726, 0xFF1A1205),
            new Th("Сталь", TextureDrawable.STEEL, 0xFF17191C, 0xB80D0F11, 0x33FFFFFF,
                    0xFFEAF1F7, 0xFF8E9AA6, 0xFF5AB2FF, 0xFF06131F),
            new Th("Гранит", TextureDrawable.GRANITE, 0xFF151617, 0xB80A0B0B, 0x33FFFFFF,
                    0xFFEFF3F0, 0xFF93A098, 0xFF4CD08B, 0xFF04170E),
            new Th("Кожа", TextureDrawable.LEATHER, 0xFF2A1B13, 0xB8140C07, 0x40FFD7A8,
                    0xFFF6E9DC, 0xFFB39880, 0xFFD9A441, 0xFF1C1204),
            new Th("Лён", TextureDrawable.LINEN, 0xFF132020, 0xB8091212, 0x33FFFFFF,
                    0xFFE9F2F0, 0xFF86A09C, 0xFFE57C6A, 0xFF1F0A06)
    };

    private interface OnPick {
        void pick(int index);
    }

    // -------------------------------------------------------------- состояние

    private SharedPreferences prefs;
    private float density;

    private int themeIdx;
    private int fontIdx;
    private int productIdx;
    private int saltIdx;
    private boolean useKg = true;
    private String weightText = "";
    private boolean settingsOpen = false;

    private final List<Typeface> faces = new ArrayList<>();
    private Th theme;
    private Typeface typeface = Typeface.DEFAULT;

    // ------------------------------------------------------- ссылки на виды

    private ScrollView root;
    private LinearLayout settingsCard;
    private TextView resultSub;
    private TextView lblNitrite;
    private TextView lblTable;
    private TextView lblSugar;
    private TextView saltNote;
    private View rowNitrite;
    private View rowTable;
    private final TextView[] vals = new TextView[7];
    private final float[] shown = new float[7];
    private final ValueAnimator[] anims = new ValueAnimator[7];
    private final double[] spicePct = new double[3];
    private final EditText[] spiceEdits = new EditText[3];
    private boolean suppressSpice = false;
    private final TextView[] spiceResultLbl = new TextView[3];

    // ------------------------------------------------------------- жизненный цикл

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("rin_zasolka", MODE_PRIVATE);
        density = getResources().getDisplayMetrics().density;

        loadFonts();

        themeIdx = clamp(prefs.getInt("theme", 0), THEMES.length);
        fontIdx = clamp(prefs.getInt("font", 0), faces.size());
        productIdx = clamp(prefs.getInt("product", 0), PRODUCTS.length);
        saltIdx = clamp(prefs.getInt("salt", SALT_NITRITE), 3);
        useKg = prefs.getBoolean("kg", true);
        loadSpices();

        buildUi(false);
    }

    private void loadSpices() {
        for (int i = 0; i < 3; i++) {
            spicePct[i] = prefs.getFloat("sp_" + productIdx + "_" + i,
                    (float) SPICE_DEFAULT[productIdx][i]);
        }
    }

    private void saveSpice(int i) {
        prefs.edit().putFloat("sp_" + productIdx + "_" + i, (float) spicePct[i]).apply();
    }

    private void refreshSpiceFields() {
        suppressSpice = true;
        for (int i = 0; i < 3; i++) {
            if (spiceEdits[i] != null) {
                spiceEdits[i].setText(num(spicePct[i], 2));
            }
        }
        suppressSpice = false;
    }

    private static int clamp(int v, int size) {
        if (size <= 0) {
            return 0;
        }
        if (v < 0 || v >= size) {
            return 0;
        }
        return v;
    }

    private void loadFonts() {
        Set<String> present = new HashSet<>();
        try {
            String[] list = getAssets().list("fonts");
            if (list != null) {
                present.addAll(Arrays.asList(list));
            }
        } catch (IOException ignored) {
            // нет шрифтов в assets: используем системный
        }
        for (String file : FONT_FILES) {
            if (faces.size() >= MAX_FONTS) {
                break;
            }
            if (!present.contains(file)) {
                continue;
            }
            try {
                faces.add(Typeface.createFromAsset(getAssets(), "fonts/" + file));
            } catch (RuntimeException ignored) {
                // повреждённый файл: пропускаем
            }
        }
        if (faces.isEmpty()) {
            faces.add(Typeface.DEFAULT);
        }
    }

    // ------------------------------------------------------------------- UI

    private void rebuild() {
        int sy = root != null ? root.getScrollY() : 0;
        buildUi(true);
        final int scrollTo = sy;
        root.post(() -> root.scrollTo(0, scrollTo));
    }

    private void buildUi(boolean fadeIn) {
        theme = THEMES[themeIdx];
        typeface = faces.get(fontIdx);

        getWindow().setStatusBarColor(theme.base);
        getWindow().setNavigationBarColor(theme.base);

        root = new ScrollView(this);
        root.setBackground(new TextureDrawable(theme.texture, theme.base));
        root.setVerticalScrollBarEnabled(false);
        root.setFillViewport(false);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(24), dp(16), dp(32));
        root.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        List<View> animated = new ArrayList<>();

        // ---- шапка
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = tv("Rin-zasolka", 30, theme.accent);
        TextView subtitle = tv("Расчёт соли и сахара для засолки", 13, theme.dim);
        titles.addView(title);
        titles.addView(subtitle);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final AnimButton settingsBtn = chip("Оформление", false, 13);
        settingsBtn.setPadding(dp(14), dp(10), dp(14), dp(10));
        settingsBtn.setOnClickListener(v -> toggleSettings());
        header.addView(settingsBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(header, mlp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, 0, 0, dp(16)));
        animated.add(header);

        // ---- оформление: темы и шрифты
        settingsCard = card();
        settingsCard.addView(label("Тема"));
        String[] themeNames = new String[THEMES.length];
        for (int i = 0; i < THEMES.length; i++) {
            themeNames[i] = THEMES[i].name;
        }
        settingsCard.addView(chipRow(themeNames, themeIdx, 13, i -> {
            themeIdx = i;
            prefs.edit().putInt("theme", i).apply();
            rebuild();
        }), mlp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, dp(8), 0, dp(16)));

        settingsCard.addView(label("Шрифт"));
        for (int i = 0; i < faces.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int k = 0; k < 2; k++) {
                int idx = i + k;
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                p.setMargins(dp(3), dp(3), dp(3), dp(3));
                if (idx < faces.size()) {
                    AnimButton b = chip("Засолка", idx == fontIdx, 17);
                    b.setTypeface(faces.get(idx));
                    final int pick = idx;
                    b.setOnClickListener(v -> {
                        fontIdx = pick;
                        prefs.edit().putInt("font", pick).apply();
                        rebuild();
                    });
                    row.addView(b, p);
                } else {
                    row.addView(new View(this), p);
                }
            }
            settingsCard.addView(row, mlp(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 0));
        }
        settingsCard.setVisibility(settingsOpen ? View.VISIBLE : View.GONE);
        col.addView(settingsCard, mlp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(12)));

        // ---- что солим
        LinearLayout productCard = card();
        productCard.addView(label("Что солим"));
        productCard.addView(chipRow(PRODUCTS, productIdx, 17, i -> {
            productIdx = i;
            prefs.edit().putInt("product", i).apply();
            loadSpices();
            refreshSpiceFields();
            updateResult(true);
        }), mlp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, dp(8), 0, 0));
        col.addView(productCard, mlp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(12)));
        animated.add(productCard);

        // ---- вес
        LinearLayout weightCard = card();
        weightCard.addView(label("Вес продукта"));

        LinearLayout weightRow = new LinearLayout(this);
        weightRow.setOrientation(LinearLayout.HORIZONTAL);
        weightRow.setGravity(Gravity.CENTER_VERTICAL);

        EditText et = new EditText(this);
        et.setText(weightText);
        et.setHint("0");
        et.setHintTextColor(theme.dim);
        et.setTextColor(theme.text);
        et.setTypeface(typeface);
        et.setTextSize(30);
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        et.setImeOptions(EditorInfo.IME_ACTION_DONE);
        et.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable fieldBg = new GradientDrawable();
        fieldBg.setCornerRadius(dp(14));
        fieldBg.setColor(0x66000000);
        fieldBg.setStroke(dp(2), theme.accent);
        et.setBackground(fieldBg);
        et.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                weightText = s.toString();
                updateResult(true);
            }
        });
        weightRow.addView(et, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout unitRow = chipRow(new String[]{"кг", "г"}, useKg ? 0 : 1, 17, i -> {
            useKg = (i == 0);
            prefs.edit().putBoolean("kg", useKg).apply();
            updateResult(true);
        });
        LinearLayout.LayoutParams unitLp = new LinearLayout.LayoutParams(
                dp(130), ViewGroup.LayoutParams.WRAP_CONTENT);
        unitLp.setMargins(dp(10), 0, 0, 0);
        weightRow.addView(unitRow, unitLp);

        weightCard.addView(weightRow, mlp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(8), 0, 0));
        col.addView(weightCard, mlp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(12)));
        animated.add(weightCard);

        // ---- соль
        LinearLayout saltCard = card();
        saltCard.addView(label("Какая соль"));
        saltCard.addView(chipRow(new String[]{"Нитритная", "Поваренная", "50 / 50"}, saltIdx, 15, i -> {
            saltIdx = i;
            prefs.edit().putInt("salt", i).apply();
            updateResult(true);
        }), mlp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                0, dp(8), 0, dp(10)));
        saltNote = tv("", 13, theme.dim);
        saltCard.addView(saltNote);
        col.addView(saltCard, mlp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(12)));
        animated.add(saltCard);

        // ---- специи
        LinearLayout spiceCard = card();
        spiceCard.addView(label("Специи, % от веса"));
        for (int i = 0; i < 3; i++) {
            final int k = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(6), 0, dp(2));

            TextView name = tv(SPICES[i], 16, theme.text);
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            EditText pe = new EditText(this);
            pe.setText(num(spicePct[i], 2));
            pe.setTextColor(theme.text);
            pe.setTypeface(typeface);
            pe.setTextSize(18);
            pe.setGravity(Gravity.CENTER);
            pe.setSingleLine(true);
            pe.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            pe.setPadding(dp(8), dp(8), dp(8), dp(8));
            GradientDrawable pbg = new GradientDrawable();
            pbg.setCornerRadius(dp(12));
            pbg.setColor(0x66000000);
            pbg.setStroke(dp(1), theme.stroke);
            pe.setBackground(pbg);
            pe.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    if (suppressSpice) {
                        return;
                    }
                    double v = 0;
                    try {
                        String t = s.toString().trim().replace(',', '.');
                        if (!t.isEmpty() && !t.equals(".")) {
                            v = Double.parseDouble(t);
                        }
                    } catch (NumberFormatException ignored) {
                        v = 0;
                    }
                    if (Double.isNaN(v) || Double.isInfinite(v) || v < 0) {
                        v = 0;
                    }
                    spicePct[k] = v;
                    saveSpice(k);
                    updateResult(true);
                }
            });
            spiceEdits[i] = pe;
            row.addView(pe, new LinearLayout.LayoutParams(dp(88), ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView pct = tv("%", 16, theme.dim);
            pct.setPadding(dp(8), 0, 0, 0);
            row.addView(pct);
            spiceCard.addView(row);
        }
        TextView spiceNote = tv("Ориентир по рецептам для выбранного продукта. Можно менять.", 12, theme.dim);
        spiceCard.addView(spiceNote, mlp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(8), 0, 0));
        col.addView(spiceCard, mlp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(12)));
        animated.add(spiceCard);

        // ---- результат
        LinearLayout resultCard = card();
        resultCard.addView(label("Результат"));
        resultSub = tv("", 17, theme.text);
        resultCard.addView(resultSub, mlp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(6), 0, dp(6)));

        TextView[] lblOut = new TextView[3];
        rowNitrite = resultRow("Соль нитритная", 0, 26, true, lblOut, 0);
        rowTable = resultRow("Соль поваренная", 1, 26, true, lblOut, 1);
        View rowSugar = resultRow("Сахар", 2, 26, true, lblOut, 2);
        lblNitrite = lblOut[0];
        lblTable = lblOut[1];
        lblSugar = lblOut[2];
        resultCard.addView(rowNitrite);
        resultCard.addView(rowTable);
        resultCard.addView(rowSugar);

        TextView[] spiceLbl = new TextView[3];
        for (int i = 0; i < 3; i++) {
            View sr = resultRow(SPICES[i], 4 + i, 22, true, spiceLbl, i);
            spiceResultLbl[i] = spiceLbl[i];
            resultCard.addView(sr);
        }

        View divider = new View(this);
        divider.setBackgroundColor(theme.stroke);
        resultCard.addView(divider, mlp(ViewGroup.LayoutParams.MATCH_PARENT, dp(1),
                0, dp(6), 0, dp(6)));

        TextView[] totalLbl = new TextView[3];
        View rowTotal = resultRow("Итого смесь", 3, 18, false, totalLbl, 0);
        resultCard.addView(rowTotal);

        col.addView(resultCard, mlp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(12)));
        animated.add(resultCard);

        TextView footer = tv("2% соли и 1% сахара от веса продукта, специи по процентам выше", 12, theme.dim);
        footer.setGravity(Gravity.CENTER);
        col.addView(footer, mlp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(4), 0, 0));

        setContentView(root);
        updateResult(false);

        if (fadeIn) {
            root.setAlpha(0f);
            root.animate().alpha(1f).setDuration(260).start();
        } else {
            int n = 0;
            for (View v : animated) {
                v.setAlpha(0f);
                v.setTranslationY(dp(28));
                v.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setStartDelay(n * 70L)
                        .setDuration(380)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
                n++;
            }
        }
    }

    private void toggleSettings() {
        settingsOpen = !settingsOpen;
        if (settingsOpen) {
            settingsCard.setAlpha(0f);
            settingsCard.setTranslationY(-dp(14));
            settingsCard.setVisibility(View.VISIBLE);
            settingsCard.animate().alpha(1f).translationY(0f).setDuration(260).start();
        } else {
            settingsCard.animate()
                    .alpha(0f)
                    .translationY(-dp(14))
                    .setDuration(200)
                    .withEndAction(() -> settingsCard.setVisibility(View.GONE))
                    .start();
        }
    }

    // ------------------------------------------------------------- расчёт

    private double weightInGrams() {
        String s = weightText.trim().replace(',', '.');
        if (s.isEmpty() || s.equals(".")) {
            return 0;
        }
        try {
            double v = Double.parseDouble(s);
            if (Double.isNaN(v) || Double.isInfinite(v) || v <= 0) {
                return 0;
            }
            return useKg ? v * 1000.0 : v;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void updateResult(boolean animate) {
        if (resultSub == null) {
            return;
        }
        double g = weightInGrams();
        boolean ok = g > 0;

        double salt = g * SALT_PERCENT;
        double sugar = g * SUGAR_PERCENT;
        double nitrite = 0;
        double table = 0;
        if (saltIdx == SALT_NITRITE) {
            nitrite = salt;
        } else if (saltIdx == SALT_TABLE) {
            table = salt;
        } else {
            nitrite = salt / 2.0;
            table = salt / 2.0;
        }
        double[] spiceG = new double[3];
        double total = salt + sugar;
        for (int i = 0; i < 3; i++) {
            spiceG[i] = g * spicePct[i] / 100.0;
            total += spiceG[i];
            if (spiceResultLbl[i] != null) {
                spiceResultLbl[i].setText(SPICES[i] + " · " + num(spicePct[i], 2) + "%");
            }
        }

        rowNitrite.setVisibility(saltIdx == SALT_TABLE ? View.GONE : View.VISIBLE);
        rowTable.setVisibility(saltIdx == SALT_NITRITE ? View.GONE : View.VISIBLE);

        boolean mix = saltIdx == SALT_MIX;
        lblNitrite.setText(mix ? "Соль нитритная · 1%" : "Соль нитритная · 2%");
        lblTable.setText(mix ? "Соль поваренная · 1%" : "Соль поваренная · 2%");
        lblSugar.setText("Сахар · 1%");

        if (saltIdx == SALT_NITRITE) {
            saltNote.setText("2% нитритной соли от веса продукта");
        } else if (saltIdx == SALT_TABLE) {
            saltNote.setText("2% поваренной соли от веса продукта");
        } else {
            saltNote.setText("Обе соли поровну: по 1% нитритной и поваренной (всего 2%)");
        }

        if (ok) {
            String w = g >= 1000 ? num(g / 1000.0, 3) + " кг" : num(g, 1) + " г";
            resultSub.setText(PRODUCTS[productIdx] + " · " + w);
        } else {
            resultSub.setText("Введите вес продукта");
        }

        setValue(0, ok ? nitrite : -1, animate);
        setValue(1, ok ? table : -1, animate);
        setValue(2, ok ? sugar : -1, animate);
        setValue(3, ok ? total : -1, animate);
        for (int i = 0; i < 3; i++) {
            setValue(4 + i, ok ? spiceG[i] : -1, animate);
        }
    }

    private void setValue(int k, double target, boolean animate) {
        final TextView view = vals[k];
        if (view == null) {
            return;
        }
        if (anims[k] != null) {
            anims[k].cancel();
            anims[k] = null;
        }
        if (target < 0) {
            shown[k] = 0f;
            view.setText("— г");
            return;
        }
        final float to = (float) target;
        if (!animate) {
            shown[k] = to;
            view.setText(grams(to));
            return;
        }
        final int idx = k;
        ValueAnimator va = ValueAnimator.ofFloat(shown[k], to);
        va.setDuration(280);
        va.setInterpolator(new DecelerateInterpolator());
        va.addUpdateListener(a -> {
            float v = (Float) a.getAnimatedValue();
            shown[idx] = v;
            view.setText(grams(v));
        });
        anims[k] = va;
        va.start();
    }

    private static String grams(double v) {
        return num(v, v < 10 ? 2 : 1) + " г";
    }

    /** Число с запятой и без хвостовых нулей. */
    private static String num(double v, int decimals) {
        String s = String.format(RU, "%." + decimals + "f", v);
        if (s.contains(",")) {
            while (s.endsWith("0")) {
                s = s.substring(0, s.length() - 1);
            }
            if (s.endsWith(",")) {
                s = s.substring(0, s.length() - 1);
            }
        }
        return s;
    }

    // ------------------------------------------------------ строительные блоки

    private int dp(int v) {
        return (int) (v * density + 0.5f);
    }

    private LinearLayout.LayoutParams mlp(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(l, t, r, b);
        return p;
    }

    private TextView tv(String text, float sp, int color) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setTypeface(typeface);
        return v;
    }

    private TextView label(String text) {
        TextView v = tv(text.toUpperCase(RU), 12, theme.dim);
        v.setLetterSpacing(0.1f);
        return v;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(20));
        g.setColor(theme.card);
        g.setStroke(dp(1), theme.stroke);
        c.setBackground(g);
        return c;
    }

    private AnimButton chip(String text, boolean selected, float sp) {
        AnimButton b = new AnimButton(this);
        b.setText(text);
        b.setTextSize(sp);
        b.setTypeface(typeface);
        b.setSingleLine(true);
        b.setPadding(dp(6), dp(12), dp(6), dp(12));
        styleChip(b, selected);
        return b;
    }

    private void styleChip(AnimButton b, boolean selected) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(14));
        if (selected) {
            g.setColor(theme.accent);
            b.setTextColor(theme.onAccent);
        } else {
            g.setColor(0x33000000);
            g.setStroke(dp(1), theme.stroke);
            b.setTextColor(theme.text);
        }
        b.setBackground(g);
    }

    private LinearLayout chipRow(String[] labels, int selected, float sp, OnPick cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final AnimButton[] btns = new AnimButton[labels.length];
        for (int i = 0; i < labels.length; i++) {
            AnimButton b = chip(labels[i], i == selected, sp);
            btns[i] = b;
            final int idx = i;
            b.setOnClickListener(v -> {
                for (int j = 0; j < btns.length; j++) {
                    styleChip(btns[j], j == idx);
                }
                cb.pick(idx);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p.setMargins(dp(3), 0, dp(3), 0);
            row.addView(b, p);
        }
        return row;
    }

    /** Строка результата: слева название, справа вес. */
    private LinearLayout resultRow(String label, int valueIdx, float valueSp, boolean accent,
                                   TextView[] labelOut, int labelIdx) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));

        TextView l = tv(label, 16, theme.text);
        labelOut[labelIdx] = l;
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView v = tv("— г", valueSp, accent ? theme.accent : theme.text);
        v.setGravity(Gravity.END);
        row.addView(v, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        vals[valueIdx] = v;
        return row;
    }
}
