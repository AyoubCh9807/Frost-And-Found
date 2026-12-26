package com.example.examplemod;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleUnaryOperator;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public class SnowGlobeScreen extends Screen {

    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                    .withZone(ZoneId.systemDefault());

    private static final String[] TINT_NAMES = {
            "Blue", "Green", "Red", "Yellow", "Orange",
            "White", "Black", "Purple", "Pink"
    };

    private static final int[] TINT_COLORS = {
            0x55CCFF, 0x55FF66, 0xFF4444, 0xFFEE55,
            0xFFAA44, 0xFFFFFF, 0x111111, 0xAA55FF,
            0xFF77CC
    };

    private static final int NAVY = 0xEE091522;
    private static final int INNER = 0xE8102232;
    private static final int PANEL_BORDER = 0xFF477C9D;
    private static final int ICE = 0xFF9BE6FF;
    private static final int ICE_BRIGHT = 0xFFDAF7FF;
    private static final int TEXT = 0xFFE1F4FF;
    private static final int MUTED = 0xFF8CAFC5;
    private static final int DIVIDER = 0xFF31546C;

    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 234;

    private static final double MAX_SIZE = 128;
    private static final float[] SPEEDS = {0.5f, 1.0f, 2.0f};

    private final List<Skin> skins = new ArrayList<>();
    private final List<SnowSlider> sliders = new ArrayList<>();

    private final BlockPos pos;
    private SnowGlobeSettings settings;

    private EditBox nameBox;
    private EditBox widthBox;
    private EditBox heightBox;

    private String lastValidWidth;
    private String lastValidHeight;

    private String draftName;
    private String draftWidth;
    private String draftHeight;

    private boolean guardingInput;
    private int tab = 0;

    private String stubMode = "ONCE";
    private float stubSpeed = 1.0f;
    private boolean stubMirror = false;
    private int stubTint = 0x55CCFF;
    private float stubOpacity = 0.65f;
    private boolean stubShowPlayer = true;
    private boolean stubShowBlocks = true;
    private boolean stubShowLook = true;
    private boolean stubLocked = false;

    private boolean confirmClear = false;

    public SnowGlobeScreen(BlockPos pos, SnowGlobeSettings initial) {
        super(Component.literal("Snow Globe"));

        this.pos = pos;

        this.settings = (
                initial == null
                        ? SnowGlobeSettings.defaults()
                        : initial
        ).clamped();

        syncStubsFromSettings();
    }

    private void syncStubsFromSettings() {
        stubMode = settings.playbackMode();
        stubSpeed = settings.speed();
        stubMirror = settings.mirror();
        stubTint = settings.tintRgb();
        stubOpacity = settings.opacity();
        stubShowPlayer = settings.showPlayer();
        stubShowBlocks = settings.showBlocks();
        stubShowLook = settings.showLookVector();
        stubLocked = settings.locked();
    }

    private int left() {
        return width / 2 - PANEL_WIDTH / 2;
    }

    private int top() {
        return height / 2 - PANEL_HEIGHT / 2;
    }

    private void cacheDraft() {
        if (nameBox != null) draftName = nameBox.getValue();
        if (widthBox != null) draftWidth = widthBox.getValue();
        if (heightBox != null) draftHeight = heightBox.getValue();
    }

    @Override
    protected void init() {
        skins.clear();
        sliders.clear();

        int x = left();
        int y = top();

        nameBox = new EditBox(
                font,
                x + 16, y + 46,
                268, 19,
                Component.literal("Memory name")
        );

        nameBox.setMaxLength(32);
        nameBox.setValue(
                draftName != null ? draftName : settings.recordingName()
        );

        nameBox.setHint(Component.literal("Give this memory a name..."));
        addRenderableWidget(nameBox);

        lastValidWidth = draftWidth != null
                ? draftWidth
                : formatDim(settings.widthBlocks());

        widthBox = new EditBox(
                font,
                x + 16, y + 84,
                128, 19,
                Component.literal("Width")
        );

        widthBox.setValue(lastValidWidth);

        widthBox.setResponder(text -> {
            if (guardingInput) return;

            if (GlobeNumberInput.isValidDraft(text) && withinLimit(text)) {
                lastValidWidth = text;
                draftWidth = text;
            } else {
                guardingInput = true;
                widthBox.setValue(lastValidWidth);
                guardingInput = false;
            }
        });

        addRenderableWidget(widthBox);

        lastValidHeight = draftHeight != null
                ? draftHeight
                : formatDim(settings.heightBlocks());

        heightBox = new EditBox(
                font,
                x + 156, y + 84,
                128, 19,
                Component.literal("Height")
        );

        heightBox.setValue(lastValidHeight);

        heightBox.setResponder(text -> {
            if (guardingInput) return;

            if (GlobeNumberInput.isValidDraft(text) && withinLimit(text)) {
                lastValidHeight = text;
                draftHeight = text;
            } else {
                guardingInput = true;
                heightBox.setValue(lastValidHeight);
                guardingInput = false;
            }
        });

        addRenderableWidget(heightBox);

        Tooltip limit = Tooltip.create(Component.literal("Up to 128 blocks."));
        widthBox.setTooltip(limit);
        heightBox.setTooltip(limit);

        addButton(
                "Record",
                "Replace the current memory with a new recording.",
                x + 16, y + 111, 84, 21,
                b -> {
                    saveAndSyncSettings();
                    ClientPacketDistributor.sendToServer(
                            new SnowGlobeAction(pos, true)
                    );
                    onClose();
                }
        );

        Button play = addButton(
                "Play",
                "Play the saved memory.",
                x + 108, y + 111, 84, 21,
                b -> {
                    saveAndSyncSettings();
                    ClientPacketDistributor.sendToServer(
                            new SnowGlobeAction(pos, false)
                    );
                    onClose();
                }
        );
        play.active = settings.recordedAtEpochMs() > 0L;

        addButton(
                "Stop",
                "Stop recording or playback.",
                x + 200, y + 111, 84, 21,
                b -> {
                    ClientPacketDistributor.sendToServer(
                            new SnowGlobeCommand(
                                    pos,
                                    SnowGlobeCommand.STOP
                            )
                    );
                    onClose();
                }
        );

        addTab("Playback", Items.CLOCK, 0, x + 18, y + 138);
        addTab("Appearance", Items.SPYGLASS, 1, x + 107, y + 138);
        addTab("Safety", Items.SHIELD, 2, x + 196, y + 138);

        int contentY = y + 168;

        if (tab == 0) {

            addButton(
                    "Mode: " + displayMode(),
                    "Once, Loop, Ping Pong, or Off (disables playback).",
                    x + 16, contentY, 128, 21,
                    b -> {
                        stubMode = switch (stubMode) {
                            case "OFF" -> "ONCE";
                            case "ONCE" -> "LOOP";
                            case "LOOP" -> "PING_PONG";
                            default -> "OFF";
                        };

                        b.setMessage(Component.literal(
                                "Mode: " + displayMode()
                        ));
                    }
            );

            addSlider(
                    "Change playback speed.",
                    x + 156, contentY, 128,
                    speedIndex() / 2.0,
                    value -> Math.round(value * 2) / 2.0,
                    value -> stubSpeed = SPEEDS[(int) Math.round(value * 2)],
                    value -> "Speed: " + SPEEDS[(int) Math.round(value * 2)] + "x"
            );

            addButton(
                    "Mirror: " + onOff(stubMirror),
                    "Flip the recording east to west.",
                    x + 16, contentY + 24, 128, 21,
                    b -> {
                        stubMirror = !stubMirror;
                        b.setMessage(Component.literal(
                                "Mirror: " + onOff(stubMirror)
                        ));
                    }
            );

            addButton(
                    "Preview Area",
                    "Show the recording boundaries.",
                    x + 156, contentY + 24, 128, 21,
                    b -> {
                        saveAndSyncSettings();

                        ClientPacketDistributor.sendToServer(
                                new SnowGlobeCommand(
                                        pos,
                                        SnowGlobeCommand.PREVIEW
                                )
                        );

                        onClose();
                    }
            );
        }

        else if (tab == 1) {

            Button tint = addButton(
                    "Tint",
                    "Cycle through the available colours.",
                    x + 16, contentY, 128, 21,
                    b -> {
                        stubTint = TINT_COLORS[
                                (tintIndex(stubTint) + 1)
                                        % TINT_COLORS.length
                        ];

                        b.setMessage(tintLabel());
                    }
            );
            tint.setMessage(tintLabel());

            addSlider(
                    "How solid the hologram will look.",
                    x + 156, contentY, 128,
                    (Math.max(0.25, Math.min(1.0, stubOpacity)) - 0.25) / 0.75,
                    value -> Math.round(value * 15) / 15.0,
                    value -> stubOpacity = (float) (0.25 + value * 0.75),
                    value -> "Opacity: " + Math.round((0.25 + value * 0.75) * 100) + "%"
            );

            addButton(
                    "Player: " + onOff(stubShowPlayer),
                    "Show or hide the ghost player.",
                    x + 16, contentY + 24, 84, 21,
                    b -> {
                        stubShowPlayer = !stubShowPlayer;
                        b.setMessage(Component.literal(
                                "Player: " + onOff(stubShowPlayer)
                        ));
                    }
            );

            addButton(
                    "Blocks: " + onOff(stubShowBlocks),
                    "Show or hide recorded block changes.",
                    x + 108, contentY + 24, 84, 21,
                    b -> {
                        stubShowBlocks = !stubShowBlocks;
                        b.setMessage(Component.literal(
                                "Blocks: " + onOff(stubShowBlocks)
                        ));
                    }
            );

            addButton(
                    "Look: " + onOff(stubShowLook),
                    "Show or hide the player's look direction.",
                    x + 200, contentY + 24, 84, 21,
                    b -> {
                        stubShowLook = !stubShowLook;
                        b.setMessage(Component.literal(
                                "Look: " + onOff(stubShowLook)
                        ));
                    }
            );
        }

        else {

            addButton(
                    "Lock: " + onOff(stubLocked),
                    "Restrict settings and mining to the owner.",
                    x + 16, contentY, 128, 21,
                    b -> {
                        stubLocked = !stubLocked;

                        b.setMessage(Component.literal(
                                "Lock: " + onOff(stubLocked)
                        ));

                        saveAndSyncSettings();
                    }
            );

            addButton(
                    confirmClear ? "Confirm Clear?" : "Clear",
                    "Erase the saved memory. Requires confirmation.",
                    x + 156, contentY, 128, 21,
                    b -> {
                        if (!confirmClear) {
                            confirmClear = true;

                            b.setMessage(Component.literal(
                                    "Confirm Clear?"
                            ));
                        } else {
                            confirmClear = false;

                            ClientPacketDistributor.sendToServer(
                                    new SnowGlobeCommand(
                                            pos,
                                            SnowGlobeCommand.CLEAR
                                    )
                            );

                            // close without re-saving the old settings
                            SnowGlobeScreen.super.onClose();
                        }
                    }
            );
        }
    }

    private Button addButton(
            String label,
            String tooltip,
            int x,
            int y,
            int w,
            int h,
            Button.OnPress action
    ) {
        Button button = addRenderableWidget(
                Button.builder(Component.literal(label), action)
                        .bounds(x, y, w, h)
                        .tooltip(Tooltip.create(Component.literal(tooltip)))
                        .build()
        );

        skins.add(new Skin(button, iconFor(label), -1));
        return button;
    }

    private void addTab(String label, Item icon, int index, int x, int y) {
        Button button = addRenderableWidget(
                Button.builder(Component.literal(label), b -> {
                    cacheDraft();
                    tab = index;
                    confirmClear = false;
                    rebuildWidgets();
                })
                        .bounds(x, y, 86, 22)
                        .build()
        );

        skins.add(new Skin(button, new ItemStack(icon), index));
    }

    private void addSlider(
            String tooltip,
            int x,
            int y,
            int w,
            double start,
            DoubleUnaryOperator snap,
            DoubleConsumer apply,
            DoubleFunction<String> label
    ) {
        SnowSlider slider = new SnowSlider(x, y, w, start, snap, apply, label);
        slider.setTooltip(Tooltip.create(Component.literal(tooltip)));
        sliders.add(addRenderableWidget(slider));
    }

    private static ItemStack iconFor(String label) {
        return switch (label) {
            case "Record" -> new ItemStack(Items.REDSTONE);
            case "Play" -> new ItemStack(Items.SNOWBALL);
            case "Stop" -> new ItemStack(Items.BARRIER);
            default -> ItemStack.EMPTY;
        };
    }

    private Component tintLabel() {
        int shown = stubTint == 0x111111 ? 0x777777 : stubTint;

        return Component.literal("Tint: ")
                .append(Component.literal(tintName(stubTint)).withColor(shown));
    }

    private int speedIndex() {
        return stubSpeed < 0.75f ? 0 : stubSpeed < 1.5f ? 1 : 2;
    }

    private static boolean withinLimit(String text) {
        return GlobeNumberInput.parsePositive(text).orElse(0) <= MAX_SIZE;
    }

    private String displayMode() {
        return switch (stubMode) {
            case "PING_PONG" -> "Ping Pong";
            default -> stubMode.substring(0, 1)
                    + stubMode.substring(1).toLowerCase();
        };
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    private void saveAndSyncSettings() {
        double w = GlobeNumberInput.parsePositive(
                widthBox.getValue()
        ).orElse(settings.widthBlocks());

        double h = GlobeNumberInput.parsePositive(
                heightBox.getValue()
        ).orElse(settings.heightBlocks());

        settings = new SnowGlobeSettings(
                nameBox.getValue(),
                settings.recordedAtEpochMs(),
                w,
                h,
                stubMode,
                stubSpeed,
                settings.startOffsetTicks(),
                stubMirror,
                stubTint,
                stubOpacity,
                stubShowPlayer,
                stubShowBlocks,
                stubShowLook,
                stubLocked
        ).clamped();

        cacheDraft();

        if (minecraft != null && minecraft.level != null
                && minecraft.level.getBlockEntity(pos)
                instanceof SnowGlobeBlockEntity globe) {

            globe.setSettingsFromClient(settings);
        }

        ClientPacketDistributor.sendToServer(
                new SnowGlobeUpdateSettings(pos, settings)
        );
    }

    @Override
    public void onClose() {
        saveAndSyncSettings();
        super.onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int x = left();
        int y = top();

        graphics.fill(
                x - 2, y - 2,
                x + PANEL_WIDTH + 2, y + PANEL_HEIGHT + 2,
                0xB8203E53
        );

        graphics.fill(
                x, y,
                x + PANEL_WIDTH, y + PANEL_HEIGHT,
                NAVY
        );

        graphics.fill(
                x + 5, y + 5,
                x + PANEL_WIDTH - 5, y + PANEL_HEIGHT - 5,
                INNER
        );

        drawSnow(graphics);

        graphics.outline(
                x, y,
                PANEL_WIDTH, PANEL_HEIGHT,
                PANEL_BORDER
        );

        graphics.outline(
                x + 3, y + 3,
                PANEL_WIDTH - 6, PANEL_HEIGHT - 6,
                0x664C9BC2
        );

        graphics.fill(
                x + 6, y + 6,
                x + PANEL_WIDTH - 6, y + 29,
                0xA91A3850
        );

        Component title = Component.literal("SNOW GLOBE")
                .withStyle(style -> style.withBold(true));

        graphics.centeredText(font, title, x + PANEL_WIDTH / 2 + 1, y + 13, 0xFF2F6F99);
        graphics.centeredText(font, title, x + PANEL_WIDTH / 2, y + 12, ICE_BRIGHT);

        drawIcicles(graphics, x, y);
        drawSnowDrift(graphics, x, y);

        graphics.text(
                font,
                "Memory name",
                x + 16, y + 34,
                TEXT
        );

        graphics.text(
                font,
                "Width (X / Z)",
                x + 16, y + 72,
                MUTED
        );

        graphics.text(
                font,
                "Height (Y)",
                x + 156, y + 72,
                MUTED
        );

        graphics.fill(x + 16, y + 135, x + 284, y + 160, 0xFF0B1A29);
        graphics.outline(x + 16, y + 135, 268, 25, PANEL_BORDER);
        graphics.fill(x + 16, y + 160, x + 284, y + 217, 0xD0173149);
        graphics.outline(x + 16, y + 160, 268, 57, ICE);

        int across = blockSpan(widthBox, settings.widthBlocks());
        int tall = blockSpan(heightBox, settings.heightBlocks());

        // Yeah i have the ² key on my keyboard
        graphics.text(
                font,
                "Records: " + across + " x " + tall + " x " + across + " blocks",
                x + 16, y + 220,
                0xFF9BCBEA
        );

        String timestamp = settings.recordedAtEpochMs() > 0L
                ? TS_FMT.format(
                        Instant.ofEpochMilli(
                                settings.recordedAtEpochMs()
                        )
                )
                : "Not recorded";

        graphics.text(
                font,
                timestamp,
                x + PANEL_WIDTH - 112, y + 34,
                0xFF8EB7D0
        );

        super.extractRenderState(graphics);

        for (Skin skin : skins) {
            drawSkin(graphics, skin);
        }

        for (SnowSlider slider : sliders) {
            drawSlider(graphics, slider);
        }
    }

    private void drawSkin(GuiGraphicsExtractor graphics, Skin skin) {
        Button button = skin.button();
        int x = button.getX();
        int y = button.getY();
        int w = button.getWidth();
        int h = button.getHeight();
        boolean hovered = button.isHovered() || button.isFocused();
        boolean isTab = skin.tab() >= 0;
        boolean selected = isTab && skin.tab() == tab;
        boolean danger = button.getMessage().getString().startsWith("Confirm");

        int fill = selected ? 0xFFCDEFFF : hovered ? 0xFF2F5F80 : isTab ? 0xFF132B40 : 0xFF1D425C;
        if (danger) fill = 0xFF8A2F3D;
        int border = selected ? 0xFFFFFFFF : hovered ? ICE : PANEL_BORDER;
        int textColor = selected ? 0xFF0B2235 : TEXT;

        if (!button.active) {
            fill = 0xFF17232E;
            border = DIVIDER;
            textColor = 0xFF5F7788;
        }

        graphics.fill(x, y, x + w, y + h, fill);
        graphics.outline(x, y, w, h, border);

        if (selected) {
            graphics.fill(x, y + h - 1, x + w, y + h + 2, fill);
            drawSnowCap(graphics, x, y, w);
        } else {
            graphics.fill(x + 2, y + 1, x + w - 2, y + 2, 0x55FFFFFF);
        }

        ItemStack icon = skin.icon();
        int iconWidth = icon.isEmpty() ? 0 : 18;
        int start = x + (w - font.width(button.getMessage()) - iconWidth) / 2;

        if (!icon.isEmpty()) {
            graphics.item(icon, start, y + (h - 16) / 2);
        }

        graphics.text(font, button.getMessage(), start + iconWidth, y + (h - 8) / 2, textColor, !selected);
    }

    private void drawSnowCap(GuiGraphicsExtractor graphics, int x, int y, int w) {
        graphics.fill(x - 1, y - 2, x + w + 1, y + 1, 0xFFFFFFFF);

        for (int i = 4; i < w - 8; i += 13) {
            graphics.fill(x + i, y - 3, x + i + 7, y - 2, 0xFFFFFFFF);
            graphics.fill(x + i + 2, y + 1, x + i + 4, y + 3, 0xFFFFFFFF);
        }
    }

    private void drawSlider(GuiGraphicsExtractor graphics, SnowSlider slider) {
        int x = slider.getX();
        int y = slider.getY();
        int w = slider.getWidth();
        boolean hovered = slider.isHovered() || slider.isFocused();
        int knob = x + 4 + (int) (slider.position() * (w - 8));

        graphics.fill(x, y, x + w, y + 21, 0xFF132B40);
        graphics.outline(x, y, w, 21, hovered ? ICE : PANEL_BORDER);
        graphics.centeredText(font, slider.getMessage(), x + w / 2, y + 2, TEXT);
        graphics.fill(x + 4, y + 14, x + w - 4, y + 16, DIVIDER);
        graphics.fill(x + 4, y + 14, knob, y + 16, ICE);
        drawSnowball(graphics, knob, y + 15);
    }

    private void drawSnowball(GuiGraphicsExtractor graphics, int cx, int cy) {
        graphics.fill(cx - 2, cy - 4, cx + 3, cy + 5, 0xFF7FB6D6);
        graphics.fill(cx - 4, cy - 2, cx + 5, cy + 3, 0xFF7FB6D6);
        graphics.fill(cx - 3, cy - 3, cx + 4, cy + 4, 0xFFE8F8FF);
        graphics.fill(cx - 2, cy - 2, cx, cy, 0xFFFFFFFF);
        graphics.fill(cx + 1, cy + 2, cx + 3, cy + 3, 0xFFB8DDF0);
    }

    private void drawSnowDrift(GuiGraphicsExtractor graphics, int x, int y) {
        int[] heights = {3, 4, 6, 5, 4, 3, 2, 3, 5, 7, 6, 4, 3, 2, 2, 3, 4, 5, 4, 3};
        int bottom = y + PANEL_HEIGHT - 1;

        for (int i = 0; i < heights.length; i++) {
            int from = x + 1 + i * 15;
            int to = Math.min(from + 15, x + PANEL_WIDTH - 1);
            graphics.fill(from, bottom - heights[i] / 2 - 1, to, bottom, 0xCCE8F8FF);
        }
    }

    private void drawIcicles(
            GuiGraphicsExtractor graphics,
            int x,
            int y
    ) {
        int[] lengths = {
                5, 9, 4, 7, 11, 5, 8, 4, 10, 6,
                4, 8, 5, 11, 6, 4, 9, 5, 7, 4
        };

        for (int i = 0; i < lengths.length; i++) {
            int ix = x + 8 + i * 14;
            int length = lengths[i];

            graphics.fill(
                    ix, y,
                    ix + 2, y + length,
                    0xFF79B8D9
            );

            graphics.fill(
                    ix, y + length,
                    ix + 1, y + length + 2,
                    ICE
            );
        }
    }

    private void drawSnow(GuiGraphicsExtractor graphics) {
        long time = System.currentTimeMillis();

        int[] seeds = {
                13, 42, 87, 121, 174, 211, 249, 303,
                351, 390, 421, 478, 512, 557, 603, 649,
                701, 743, 788, 827, 869, 912, 954, 991
        };

        for (int i = 0; i < seeds.length; i++) {
            int seed = seeds[i];

            int speed = 1 + seed % 3;
            int x = Math.floorMod(
                    seed * 17 + (int) (time / 90L * speed),
                    width
            );

            int y = Math.floorMod(
                    seed * 31 + (int) (time / 45L * speed),
                    height
            );

            int size = seed % 4 == 0 ? 2 : 1;

            graphics.fill(
                    x, y,
                    x + size, y + size,
                    0x99BCEBFF
            );
        }
    }

    private static int blockSpan(EditBox box, double saved) {
        double value = GlobeNumberInput.parsePositive(box.getValue()).orElse(saved);
        return (int) (value / 2) * 2 + 1;
    }

    private static int tintIndex(int color) {
        for (int i = 0; i < TINT_COLORS.length; i++) {
            if (TINT_COLORS[i] == (color & 0xFFFFFF)) {
                return i;
            }
        }

        return -1;
    }

    private static String tintName(int color) {
        int index = tintIndex(color);

        return index < 0
                ? "Custom"
                : TINT_NAMES[index];
    }

    private record Skin(Button button, ItemStack icon, int tab) {
    }

    private static class SnowSlider extends AbstractSliderButton {
        private final DoubleUnaryOperator snap;
        private final DoubleConsumer apply;
        private final DoubleFunction<String> label;

        SnowSlider(int x, int y, int w, double start, DoubleUnaryOperator snap,
                   DoubleConsumer apply, DoubleFunction<String> label) {
            super(x, y, w, 21, Component.empty(), start);
            this.snap = snap;
            this.apply = apply;
            this.label = label;
            updateMessage();
        }

        double position() {
            return value;
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(label.apply(value)));
        }

        @Override
        protected void applyValue() {
            value = snap.applyAsDouble(value);
            apply.accept(value);
        }
    }

    private static String formatDim(double value) {
        return value == Math.rint(value)
                ? Long.toString((long) value)
                : Double.toString(value);
    }
}