package cn.crossdesk.mobile;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

@SuppressLint("ViewConstructor")
final class GamepadEditor extends FrameLayout {
    interface Listener {
        void save(GamepadScheme.Scheme scheme);
    }

    private final MobileUi ui;
    private final GamepadOverlay overlay;
    private final Listener listener;
    private GamepadScheme.Scheme scheme;
    private GamepadScheme.Scheme original;
    private GamepadScheme.Key selected;
    private ScrollView panel;
    private AlertDialog activeDialog;
    private boolean open;

    GamepadEditor(Context context, MobileUi ui, GamepadOverlay overlay, Listener listener) {
        super(context);
        this.ui = ui;
        this.overlay = overlay;
        this.listener = listener;
        setVisibility(GONE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void open() {
        if (open) return;
        open = true;
        original = overlay.scheme().copy();
        scheme = overlay.scheme();
        selected = null;
        setVisibility(VISIBLE);
        overlay.setEditing(true);
        buildTopBar();
        buildPanel();
    }

    boolean isOpen() {
        return open;
    }

    void save() {
        if (!open) return;
        GamepadScheme.Scheme saved = scheme.copy();
        close();
        listener.save(saved);
    }

    void cancel() {
        if (!open) return;
        overlay.setScheme(original);
        close();
    }

    void release() {
        dismissDialog();
        overlay.releaseAll();
    }

    void select(GamepadScheme.Key key) {
        if (!open) return;
        selected = key;
        overlay.setSelected(key);
        buildPanel();
    }

    void refreshSelection(GamepadScheme.Key key) {
        if (selected == key) overlay.refresh();
    }

    private void close() {
        dismissDialog();
        open = false;
        overlay.setEditing(false);
        overlay.setSelected(null);
        removeAllViews();
        panel = null;
        selected = null;
        scheme = null;
        original = null;
        setVisibility(GONE);
    }

    private void buildTopBar() {
        LinearLayout bar = ui.row();
        bar.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6));
        bar.setBackground(ui.background(0xE0202024, 14));
        addButton(bar, "+ " + L10n.tr("添加"), this::addKey);
        addButton(bar, L10n.tr("恢复默认"), this::resetDefault);
        addButton(bar, L10n.tr("取消"), this::cancel);
        addButton(bar, L10n.tr("保存"), this::save);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1, -2,
                Gravity.TOP | Gravity.LEFT);
        params.topMargin = ui.dp(72);
        params.leftMargin = ui.dp(8);
        params.rightMargin = ui.dp(8);
        addView(bar, params);
    }

    private void addButton(LinearLayout bar, String text, Runnable action) {
        TextView button = ui.action(text, Color.WHITE, action);
        button.setTextSize(12);
        button.setSingleLine();
        bar.addView(button, new LinearLayout.LayoutParams(0, ui.dp(36), 1));
    }

    private void resetDefault() {
        overlay.setScheme(GamepadScheme.defaults());
        scheme = overlay.scheme();
        selected = null;
        buildPanel();
    }

    private void buildPanel() {
        if (panel != null) removeView(panel);
        panel = null;
        if (!open || selected == null) return;
        ScrollView scroll = new ScrollView(getContext());
        panel = scroll;
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(14));
        body.setBackground(ui.background(0xE0202024, 16));
        scroll.addView(body);

        EditText name = new EditText(getContext());
        name.setText(selected.label);
        name.setHint(L10n.tr("按键名称"));
        name.setTextColor(Color.WHITE);
        name.setHintTextColor(0x99FFFFFF);
        name.setSingleLine(true);
        name.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable value) {
                if (!open || selected == null) return;
                String text = value.toString().trim();
                selected.label = text.length() > 24 ? text.substring(0, 24) : text;
                overlay.refresh();
            }
        });
        body.addView(name, new LinearLayout.LayoutParams(-1, -2));

        if (selected.type == GamepadScheme.Type.KEY) {
            body.addView(ui.action(L10n.tr("改键") + " · " + GamepadScheme.codeName(selected.code),
                    Color.WHITE, () -> pickKey(code -> {
                        if (!open || selected == null) return;
                        selected.code = code;
                        buildPanel();
                    })), new LinearLayout.LayoutParams(-1, ui.dp(40)));
        } else if (selected.type == GamepadScheme.Type.MOUSE) {
            body.addView(ui.action(L10n.tr("改键") + " · " + mouseName(selected.button),
                    Color.WHITE, this::pickMouse), new LinearLayout.LayoutParams(-1, ui.dp(40)));
        } else if (selected.type == GamepadScheme.Type.WHEEL) {
            LinearLayout modes = ui.row();
            TextView fixed = ui.action(L10n.tr("固定位置"), Color.WHITE,
                    () -> { if (open && selected != null) { selected.free = false; buildPanel(); } });
            TextView free = ui.action(L10n.tr("自由摇杆"), Color.WHITE,
                    () -> { if (open && selected != null) { selected.free = true; buildPanel(); } });
            fixed.setBackground(ui.background(selected.free ? 0xFF3A3A3E : MobileUi.BLUE, 8));
            free.setBackground(ui.background(selected.free ? MobileUi.BLUE : 0xFF3A3A3E, 8));
            modes.addView(fixed, new LinearLayout.LayoutParams(0, ui.dp(40), 1));
            modes.addView(free, new LinearLayout.LayoutParams(0, ui.dp(40), 1));
            body.addView(modes);
            addDirection(body, "↑", () -> selected.up,
                    code -> { if (open && selected != null) { selected.up = code; buildPanel(); } });
            addDirection(body, "↓", () -> selected.down,
                    code -> { if (open && selected != null) { selected.down = code; buildPanel(); } });
            addDirection(body, "←", () -> selected.left,
                    code -> { if (open && selected != null) { selected.left = code; buildPanel(); } });
            addDirection(body, "→", () -> selected.right,
                    code -> { if (open && selected != null) { selected.right = code; buildPanel(); } });
        }

        slider(body, L10n.tr("大小"), 40, 200, Math.round(selected.size),
                value -> String.valueOf(value), value -> {
                    if (open && selected != null) {
                        selected.size = value;
                        overlay.refresh();
                    }
                });
        slider(body, L10n.tr("不透明度"), 10, 100, Math.round(selected.opacity * 100f),
                value -> value + "%", value -> {
                    if (open && selected != null) {
                        selected.opacity = value / 100f;
                        overlay.refresh();
                    }
                });
        if (selected.type == GamepadScheme.Type.MOUSE
                || selected.type == GamepadScheme.Type.LOOK) {
            slider(body, L10n.tr("视角灵敏度"), 2, 50,
                    Math.round(selected.sensitivity * 10f),
                    value -> String.format(Locale.ROOT, "%.1f", value / 10f), value -> {
                        if (open && selected != null) {
                            selected.sensitivity = value / 10f;
                            overlay.refresh();
                        }
                    });
        }
        TextView delete = ui.action(L10n.tr("删除"), Color.WHITE, () -> {
            if (!open || selected == null) return;
            scheme.keys.remove(selected);
            selected = null;
            overlay.refresh();
            buildPanel();
        });
        delete.setBackground(ui.background(0xFFB42318, 8));
        body.addView(delete, new LinearLayout.LayoutParams(-1, ui.dp(40)));

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1,
                getHeight() > 0 ? getHeight() / 2 : ui.dp(260),
                Gravity.BOTTOM | Gravity.LEFT);
        params.leftMargin = ui.dp(8);
        params.rightMargin = ui.dp(8);
        params.bottomMargin = ui.dp(8);
        addView(scroll, params);
    }

    private void addDirection(LinearLayout body, String arrow,
                              IntSupplier current, IntConsumer changed) {
        TextView button = ui.action(
                arrow + "  " + GamepadScheme.codeName(current.getAsInt()), Color.WHITE,
                () -> pickKey(changed));
        body.addView(button, new LinearLayout.LayoutParams(-1, ui.dp(40)));
    }

    private void slider(LinearLayout body, String title, int min, int max, int value,
                        Function<Integer, String> formatter, IntConsumer changed) {
        LinearLayout heading = ui.row();
        TextView label = ui.text(title, 12, false);
        label.setTextColor(Color.WHITE);
        heading.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        TextView shown = ui.text(formatter.apply(value), 12, true);
        shown.setTextColor(Color.WHITE);
        heading.addView(shown);
        body.addView(heading);
        SeekBar seek = new SeekBar(getContext());
        seek.setMax(max - min);
        seek.setProgress(value - min);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int actual = progress + min;
                shown.setText(formatter.apply(actual));
                if (fromUser && open && selected != null) changed.accept(actual);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        body.addView(seek, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addKey() {
        String[] items = {
                L10n.tr("键盘键"), L10n.tr("鼠标键"), L10n.tr("视角"), L10n.tr("轮盘")
        };
        showDialog(new AlertDialog.Builder(getContext())
                .setTitle("+ " + L10n.tr("添加"))
                .setItems(items, (dialog, index) -> {
                    if (!open) return;
                    if (index == 0) {
                        pickKey(code -> addNewKey(GamepadScheme.Type.KEY, code));
                    } else if (index == 1) {
                        addNewKey(GamepadScheme.Type.MOUSE, 0);
                    } else if (index == 2) {
                        addNewKey(GamepadScheme.Type.LOOK, 0);
                    } else {
                        addNewKey(GamepadScheme.Type.WHEEL, 0);
                    }
                })
                .setNegativeButton(L10n.tr("取消"), null)
                .create());
    }

    private void addNewKey(GamepadScheme.Type type, int code) {
        if (!open) return;
        GamepadScheme.Key key = new GamepadScheme.Key();
        key.type = type;
        key.code = code;
        key.size = type == GamepadScheme.Type.WHEEL ? 150f : 64f;
        key.opacity = .3f;
        int offset = scheme.keys.size() % 3;
        key.x = .46f + offset * .06f;
        key.y = .44f + offset * .06f;
        if (type == GamepadScheme.Type.MOUSE) key.button = 1;
        if (type == GamepadScheme.Type.WHEEL) {
            key.free = true;
            key.up = 0x57;
            key.down = 0x53;
            key.left = 0x41;
            key.right = 0x44;
        }
        scheme.keys.add(key);
        selected = key;
        overlay.refresh();
        buildPanel();
    }

    private void pickMouse() {
        if (!open || selected == null) return;
        String[] items = {
                L10n.tr("鼠标左键"), L10n.tr("鼠标右键"), L10n.tr("鼠标中键")
        };
        showDialog(new AlertDialog.Builder(getContext())
                .setTitle(L10n.tr("改键"))
                .setItems(items, (dialog, index) -> {
                    if (!open || selected == null) return;
                    selected.button = index + 1;
                    buildPanel();
                })
                .setNegativeButton(L10n.tr("取消"), null)
                .create());
    }

    private void pickKey(IntConsumer changed) {
        if (!open) return;
        ScrollView scroll = new ScrollView(getContext());
        GridLayout grid = new GridLayout(getContext());
        grid.setColumnCount(6);
        grid.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));
        scroll.addView(grid);
        int[] codes = GamepadScheme.KEY_CODES;
        for (int index = 0; index < codes.length; index++) {
            int code = codes[index];
            TextView button = ui.text(GamepadScheme.codeName(code), 12, true);
            button.setGravity(Gravity.CENTER);
            button.setTextColor(MobileUi.INK);
            button.setBackground(ui.background(0xFFF0F0F2, 7));
            button.setMinWidth(0);
            button.setMinHeight(ui.dp(38));
            button.setOnClickListener(view -> {
                if (!open) return;
                changed.accept(code);
                dismissDialog();
            });
            grid.addView(button, keyLayoutParams(index));
        }
        showDialog(new AlertDialog.Builder(getContext())
                .setTitle(L10n.tr("改键"))
                .setView(scroll)
                .setNegativeButton(L10n.tr("取消"), null)
                .create());
    }

    GridLayout.LayoutParams keyLayoutParams(int index) {
        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(index / 6), GridLayout.spec(index % 6, 1, 1f));
        params.width = 0;
        params.height = ui.dp(38);
        return params;
    }

    private void showDialog(AlertDialog dialog) {
        dismissDialog();
        activeDialog = dialog;
        dialog.setOnDismissListener(value -> {
            if (activeDialog == value) activeDialog = null;
        });
        dialog.show();
    }

    private void dismissDialog() {
        if (activeDialog == null) return;
        AlertDialog dialog = activeDialog;
        activeDialog = null;
        dialog.dismiss();
    }

    private String mouseName(int button) {
        return button == 1 ? L10n.tr("鼠标左键")
                : button == 2 ? L10n.tr("鼠标右键") : L10n.tr("鼠标中键");
    }

    @Override protected void onDetachedFromWindow() {
        if (open) close();
        super.onDetachedFromWindow();
    }
}
