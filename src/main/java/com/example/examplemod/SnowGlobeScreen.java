package com.example.examplemod;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public class SnowGlobeScreen extends Screen {
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(ZoneId.systemDefault());

    private static final String[] TINT_NAMES = {
            "Blue", "Green", "Red", "Yellow", "Orange", "White", "Black", "Purple", "Pink" };
    private static final int[] TINT_COLORS = {
            0x55CCFF, 0x55FF66, 0xFF4444, 0xFFEE55, 0xFFAA44, 0xFFFFFF, 0x111111, 0xAA55FF, 0xFF77CC };

    private final BlockPos pos;
    private SnowGlobeSettings settings;

    private EditBox nameBox;
    private EditBox widthBox;
    private EditBox heightBox;
    private String lastValidWidth;
    private String lastValidHeight;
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
        this.settings = (initial == null ? SnowGlobeSettings.defaults() : initial).clamped();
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

    @Override
    protected void init() {
        int left = width / 2 - 110;
        int top = height / 2 - 96;

        nameBox = new EditBox(font, left, top + 16, 220, 18, Component.literal("Name"));
        nameBox.setMaxLength(32);
        nameBox.setValue(settings.recordingName());
        addRenderableWidget(nameBox);

        lastValidWidth = formatDim(settings.widthBlocks());
        widthBox = new EditBox(font, left, top + 52, 104, 18, Component.literal("Width"));
        widthBox.setValue(lastValidWidth);
        widthBox.setResponder(text -> {
            if (guardingInput)
                return;
            if (GlobeNumberInput.isValidDraft(text)) {
                lastValidWidth = text;
            } else {
                guardingInput = true;
                widthBox.setValue(lastValidWidth);
                guardingInput = false;
            }
        });
        addRenderableWidget(widthBox);

        lastValidHeight = formatDim(settings.heightBlocks());
        heightBox = new EditBox(font, left + 116, top + 52, 104, 18, Component.literal("Height"));
        heightBox.setValue(lastValidHeight);
        heightBox.setResponder(text -> {
            if (guardingInput)
                return;
            if (GlobeNumberInput.isValidDraft(text)) {
                lastValidHeight = text;
            } else {
                guardingInput = true;
                heightBox.setValue(lastValidHeight);
                guardingInput = false;
            }
        });
        addRenderableWidget(heightBox);

        addRenderableWidget(Button.builder(Component.literal("Record"), b -> {
            saveAndSyncSettings();
            ClientPacketDistributor.sendToServer(new SnowGlobeAction(pos, true));
            onClose();
        }).bounds(left, top + 78, 70, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Play"), b -> {
            saveAndSyncSettings();
            ClientPacketDistributor.sendToServer(new SnowGlobeAction(pos, false));
            onClose();
        }).bounds(left + 75, top + 78, 70, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Stop"), b -> {
            ClientPacketDistributor.sendToServer(new SnowGlobeCommand(pos, SnowGlobeCommand.STOP));
            onClose();
        }).bounds(left + 150, top + 78, 70, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Playback"), b -> {
            tab = 0;
            rebuildWidgets();
        })
                .bounds(left, top + 106, 70, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Appearance"), b -> {
            tab = 1;
            rebuildWidgets();
        })
                .bounds(left + 75, top + 106, 70, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Safety"), b -> {
            tab = 2;
            rebuildWidgets();
        })
                .bounds(left + 150, top + 106, 70, 18).build());

        int stubY = top + 132;
        if (tab == 0) {
            addRenderableWidget(Button.builder(Component.literal("Mode: " + stubMode), b -> {
                stubMode = switch (stubMode) {
                    case "OFF" -> "ONCE";
                    case "ONCE" -> "LOOP";
                    case "LOOP" -> "PING_PONG";
                    default -> "OFF";
                };
                b.setMessage(Component.literal("Mode: " + stubMode));
            }).bounds(left, stubY, 106, 20).build());

            addRenderableWidget(Button.builder(Component.literal("Speed: " + stubSpeed + "x"), b -> {
                stubSpeed = stubSpeed == 1.0f ? 2.0f : (stubSpeed == 2.0f ? 0.5f : 1.0f);
                b.setMessage(Component.literal("Speed: " + stubSpeed + "x"));
            }).bounds(left + 114, stubY, 106, 20).build());

            addRenderableWidget(Button.builder(Component.literal("Mirror: " + (stubMirror ? "ON" : "OFF")), b -> {
                stubMirror = !stubMirror;
                b.setMessage(Component.literal("Mirror: " + (stubMirror ? "ON" : "OFF")));
            }).bounds(left, stubY + 26, 106, 20).build());

            addRenderableWidget(Button.builder(Component.literal("Preview Area"), b -> {
                saveAndSyncSettings();
                ClientPacketDistributor.sendToServer(new SnowGlobeCommand(pos, SnowGlobeCommand.PREVIEW));
                onClose();
            }).bounds(left + 114, stubY + 26, 106, 20).build());
        } else if (tab == 1) {
            addRenderableWidget(Button.builder(Component.literal("Tint: " + tintName(stubTint)), b -> {
                stubTint = TINT_COLORS[(tintIndex(stubTint) + 1) % TINT_COLORS.length];
                b.setMessage(Component.literal("Tint: " + tintName(stubTint)));
            }).bounds(left, stubY, 106, 20).build());

            addRenderableWidget(
                    Button.builder(Component.literal("Opacity: " + Math.round(stubOpacity * 100) + "%"), b -> {
                        stubOpacity = stubOpacity >= 0.9f ? 0.35f : stubOpacity + 0.25f;
                        b.setMessage(Component.literal("Opacity: " + Math.round(stubOpacity * 100) + "%"));
                    }).bounds(left + 114, stubY, 106, 20).build());

            addRenderableWidget(Button.builder(Component.literal("Player: " + (stubShowPlayer ? "ON" : "OFF")), b -> {
                stubShowPlayer = !stubShowPlayer;
                b.setMessage(Component.literal("Player: " + (stubShowPlayer ? "ON" : "OFF")));
            }).bounds(left, stubY + 26, 70, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Blocks: " + (stubShowBlocks ? "ON" : "OFF")), b -> {
                stubShowBlocks = !stubShowBlocks;
                b.setMessage(Component.literal("Blocks: " + (stubShowBlocks ? "ON" : "OFF")));
            }).bounds(left + 75, stubY + 26, 70, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Look: " + (stubShowLook ? "ON" : "OFF")), b -> {
                stubShowLook = !stubShowLook;
                b.setMessage(Component.literal("Look: " + (stubShowLook ? "ON" : "OFF")));
            }).bounds(left + 150, stubY + 26, 70, 20).build());
        } else {
            addRenderableWidget(Button.builder(Component.literal("Lock: " + (stubLocked ? "ON" : "OFF")), b -> {
                stubLocked = !stubLocked;
                b.setMessage(Component.literal("Lock: " + (stubLocked ? "ON" : "OFF")));
                saveAndSyncSettings();
            }).bounds(left, stubY, 106, 20).build());

            addRenderableWidget(Button.builder(
                    Component.literal(confirmClear ? "Confirm Clear?" : "Clear"),
                    b -> {
                        if (!confirmClear) {
                            confirmClear = true;
                            b.setMessage(Component.literal("Confirm Clear?"));
                        } else {
                            confirmClear = false;
                            ClientPacketDistributor.sendToServer(new SnowGlobeCommand(pos, SnowGlobeCommand.CLEAR));
                            onClose();
                        }
                    }).bounds(left + 114, stubY, 106, 20).build());
        }
    }

    private void saveAndSyncSettings() {
        double w = GlobeNumberInput.parsePositive(widthBox.getValue()).orElse(settings.widthBlocks());
        double h = GlobeNumberInput.parsePositive(heightBox.getValue()).orElse(settings.heightBlocks());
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
                stubLocked).clamped();

        if (minecraft != null && minecraft.level != null
                && minecraft.level.getBlockEntity(pos) instanceof SnowGlobeBlockEntity globe) {
            globe.setSettingsFromClient(settings);
        }
        ClientPacketDistributor.sendToServer(new SnowGlobeUpdateSettings(pos, settings));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int left = width / 2 - 110;
        int top = height / 2 - 96;

        graphics.fill(left - 10, top - 14, left + 230, top + 196, 0xCC101824);
        super.extractRenderState(graphics);

        String ts = settings.recordedAtEpochMs() > 0L
                ? TS_FMT.format(Instant.ofEpochMilli(settings.recordedAtEpochMs()))
                : "Not recorded";
        graphics.text(font, "Name (" + ts + ")", left, top + 4, 0xCFE8FF, false);
        graphics.text(font, "Width (blk)", left, top + 40, 0xA9C8E8, false);
        graphics.text(font, "Height (blk)", left + 116, top + 40, 0xA9C8E8, false);

        double area = Math.min(SnowGlobeSettings.MAX_AREA_BLOCKS, settings.widthBlocks() * settings.heightBlocks());
        // Yeah i have the ² key on my keyboard
        graphics.text(font, String.format("Area: %.0f / 1024 blk²", area), left, top + 182, 0x77BBEE, false);
    }

    private static int tintIndex(int color) {
        for (int i = 0; i < TINT_COLORS.length; i++) {
            if (TINT_COLORS[i] == (color & 0xFFFFFF))
                return i;
        }
        return -1;
    }

    private static String tintName(int color) {
        int index = tintIndex(color);
        return index < 0 ? "Custom" : TINT_NAMES[index];
    }

    private static String formatDim(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : Double.toString(v);
    }
}