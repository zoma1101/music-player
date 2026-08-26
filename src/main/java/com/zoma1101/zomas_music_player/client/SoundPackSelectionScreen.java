package com.zoma1101.zomas_music_player.client;

import com.mojang.logging.LogUtils;
import com.zoma1101.zomas_music_player.ClientMusicManager;
import com.zoma1101.zomas_music_player.Music_Player;
import com.zoma1101.zomas_music_player.sound.SoundPackInfo;
// SoundPackDataManagerが提供するSoundPackクラス
import com.zoma1101.zomas_music_player.sound.SoundPackManager;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineLabel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;


public class SoundPackSelectionScreen extends Screen {
    private final Screen parentScreen;
    private SoundPackList soundPackList;
    private static final Logger LOGGER = LogUtils.getLogger();
    // 画面を開いた時点でのアクティブなパックIDと、画面上で変更中のアクティブなパックID
    private List<String> initialActivePackIds;
    private List<String> currentWorkingActivePackIds;
    private List<String> initialPackOrder;
    private List<String> currentWorkingPackOrder;

    private MultiLineLabel noPacksLabel = MultiLineLabel.EMPTY;

    public SoundPackSelectionScreen(Screen parentScreen) {
        super(Component.translatable("gui.music_player.soundpack_selection.title"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        super.init();

        List<SoundPackInfo> availablePacks = Music_Player.soundPackManager.getLoadedSoundPacks();
        this.initialActivePackIds = new ArrayList<>(Music_Player.soundPackManager.getActiveSoundPackIds());
        if (this.currentWorkingActivePackIds == null) {
            this.currentWorkingActivePackIds = new ArrayList<>(this.initialActivePackIds);
        }

        this.initialPackOrder = new ArrayList<>(Music_Player.soundPackManager.getPackOrder());
        if (this.currentWorkingPackOrder == null) {
            this.currentWorkingPackOrder = new ArrayList<>(this.initialPackOrder);
        }

        // 表示用リストを作成：currentWorkingPackOrder の順序に従って利用可能なパックを並べる
        List<SoundPackInfo> displayPacks = new ArrayList<>();
        for (String id : this.currentWorkingPackOrder) {
            availablePacks.stream().filter(p -> p.getId().equals(id)).findFirst().ifPresent(displayPacks::add);
        }
        // もし新しくロードされたパックなどがあって currentWorkingPackOrder に入っていないものがあれば末尾に追加
        for (SoundPackInfo pack : availablePacks) {
            if (!displayPacks.contains(pack)) {
                displayPacks.add(pack);
            }
        }

        this.soundPackList = new SoundPackList(this.minecraft, this.width, this.height - 64 - 32, 32, this.height - 64, 36, displayPacks, this);
        this.addWidget(this.soundPackList);


        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, (button) -> {
                    applyChanges();
                    this.onClose();
                })
                .bounds(this.width / 2 - 154, this.height - 52, 308, 20)
                .build());


        this.addRenderableWidget(Button.builder(Component.translatable("gui.music_player.soundpack_selection.open_folder"), (button) -> Util.getPlatform().openUri(SoundPackManager.SOUNDPACKS_BASE_DIR.toUri()))
                .bounds(this.width / 2 - 154, this.height - 28, 150, 20)
                .build());

        this.addRenderableWidget(Button.builder(Component.translatable("gui.music_player.soundpack_selection.reload_packs"), (button) -> reloadPacks())
                .bounds(this.width / 2 + 4, this.height - 28, 150, 20)
                .build());

        if (availablePacks.isEmpty()) {
            this.noPacksLabel = MultiLineLabel.create(this.font, Component.translatable("gui.music_player.soundpack_selection.no_packs"), this.width - 50);
        } else {
            this.noPacksLabel = MultiLineLabel.EMPTY;
        }
    }

    private void reloadPacks() {
        // SoundPackManager が null の場合のチェックを追加
        // reloadPacks時に一時的に音楽を停止 (ZipFileSystemのクローズによるエラーを防止)
        ClientMusicManager.stopMusic(false);
        Music_Player.soundPackManager.discoverAndLoadPacks();

        this.clearWidgets();
        this.init();
    }


    private void applyChanges() {
        boolean changed = false;
        if (!this.initialActivePackIds.equals(this.currentWorkingActivePackIds)) {
            Music_Player.soundPackManager.setActiveSoundPackIds(this.currentWorkingActivePackIds);
            changed = true;
        }
        if (!this.initialPackOrder.equals(this.currentWorkingPackOrder)) {
            Music_Player.soundPackManager.setPackOrder(this.currentWorkingPackOrder);
            changed = true;
        }

        if (changed) {
            this.minecraft.reloadResourcePacks();
            LOGGER.info("Applied sound pack changes (activation or order) and triggered resource reload.");
        } else {
            LOGGER.info("No changes in sound packs to apply.");
        }
    }

    public List<String> getCurrentWorkingActivePackIds() {
        return this.currentWorkingActivePackIds;
    }

    public void togglePackActivation(String packId) {
        if (this.currentWorkingActivePackIds.contains(packId)) {
            this.currentWorkingActivePackIds.remove(packId);
        } else {
            this.currentWorkingActivePackIds.add(packId);
        }
        if (this.soundPackList != null) {
            this.soundPackList.children().forEach(SoundPackList.SoundPackEntry::updateSelectedStatus);
        }
    }

    public void updateOrderFromList(List<SoundPackList.SoundPackEntry> entries) {
        List<String> newOrder = new ArrayList<>();
        for (SoundPackList.SoundPackEntry entry : entries) {
            newOrder.add(entry.getPackInfo().getId());
        }
        this.currentWorkingPackOrder = newOrder;
    }

    public void rebuildSoundPackList() {
        this.clearWidgets();
        this.init();
    }



    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTicks);
        ActiveTextCollector textRenderer = guiGraphics.textRenderer();

        if (this.soundPackList != null) {
            this.soundPackList.extractRenderState(guiGraphics, mouseX, mouseY, partialTicks); // リストを描画
        }
        guiGraphics.centeredText(this.font, this.title, this.width / 2, 15, 0xFFFFFF);
        if (this.noPacksLabel != MultiLineLabel.EMPTY && this.noPacksLabel != null) {
            this.noPacksLabel.visitLines(TextAlignment.CENTER, this.width / 2, this.height / 2 - this.noPacksLabel.getLineCount() * this.font.lineHeight / 2, 0 ,textRenderer);
        }
    }

    @Override
    public void onClose() {
        if (this.parentScreen != null) {
            super.onClose();
        } else {
            LOGGER.warn("parentScreen is null in onClose. Cannot navigate back to parent.");
        }
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (super.keyPressed(event)) {
            return true;
        }
        if (event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            if (this.parentScreen != null) {
                this.onClose();
            } else {
                LOGGER.warn("parentScreen is null when trying to close via ESC key.");
            }
            return true;
        }
        return false;
    }
}