package com.zoma1101.zomas_music_player.client;


import com.zoma1101.zomas_music_player.sound.SoundPackInfo;
import net.minecraft.client.Minecraft;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;

import static net.minecraft.resources.Identifier.fromNamespaceAndPath;

public class SoundPackList extends AbstractSelectionList<SoundPackList.SoundPackEntry> {
    public final SoundPackSelectionScreen parentScreen;

    private SoundPackEntry draggedEntry = null;
    private double dragOffsetY = 0;
    private double mouseXForDragged = 0;
    private double mouseYForDragged = 0;
    private final int entryHeight;

    public SoundPackList(Minecraft mc, int width, int height, int y0, int y1, int itemHeight, List<SoundPackInfo> packs, SoundPackSelectionScreen parent) {
        super(mc, width, height, y0, itemHeight);
        this.entryHeight = itemHeight;
        this.parentScreen = parent;
        this.centerListVertically = false;

        for (SoundPackInfo pack : packs) {
            this.addEntry(new SoundPackEntry(mc, this, pack));
        }
    }

    public SoundPackEntry getDraggedEntry() {
        return this.draggedEntry;
    }

    @Override
    public int getRowWidth() {
        return this.width - 20;
    }


    @Override
    public void setSelected(@org.jetbrains.annotations.Nullable SoundPackEntry entry) {
        super.setSelected(entry);
    }

    @Override
    public void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.parentScreen.getTitle());
        SoundPackEntry selected = this.getSelected();
        if (selected != null) {
            narrationElementOutput.add(NarratedElementType.POSITION, Component.translatable("narrator.list.select", selected.getNarration()));
        }
    }

    public int getRowLeft() {
        return this.width / 2 - this.getRowWidth() / 2;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (event.button() == 0) {
            // 親クラス of getEntryAtPosition
            SoundPackEntry entry = this.getEntryAtPosition(mouseX, mouseY);
            if (entry != null) {
                int rowLeft = this.getRowLeft();
                // チェックボックスまたはアイコン（左端から36px）のクリックならアクティブ状態のON/OFFのみ行う
                if (mouseX >= rowLeft && mouseX < rowLeft + 36) {
                    this.parentScreen.togglePackActivation(entry.packInfo.getId());
                    // 状態が変わったのでリストを再構築して並び順を即時反映
                    this.parentScreen.rebuildSoundPackList();
                    return true;
                } else {
                    // テキスト領域などのクリックならドラッグ開始（すべてのパック）
                    this.draggedEntry = entry;
                    int index = this.children().indexOf(entry);
                    // 親クラスの getRowTop を使用してエントリの上端Y座標を取得
                    int rowTop = this.getRowTop(index);
                    this.dragOffsetY = mouseY - rowTop;
                    this.mouseXForDragged = mouseX;
                    this.mouseYForDragged = mouseY;
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (this.draggedEntry != null && event.button() == 0) {
            this.mouseXForDragged = mouseX;
            this.mouseYForDragged = mouseY;

            // X座標をリストの中心に固定して、Y座標に対応するエントリを取得する
            SoundPackEntry hoveredEntry = this.getEntryAtPosition(this.width / 2.0, mouseY);
            // すべてのエントリ同士で入れ替え可能とする
            if (hoveredEntry != null) {
                int hoveredIndex = this.children().indexOf(hoveredEntry);
                int currentIndex = this.children().indexOf(this.draggedEntry);
                if (hoveredIndex >= 0 && hoveredIndex != currentIndex) {
                    // リスト内で位置を入れ替える
                    Collections.swap(this.children(), currentIndex, hoveredIndex);
                    // 親スクリーンの一時的な順序を更新
                    this.parentScreen.updateOrderFromList(this.children());
                }
            }
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && this.draggedEntry != null) {
            this.draggedEntry = null;
            // 順序変更を確定して親画面の設定に反映し、再描画
            this.parentScreen.updateOrderFromList(this.children());
            this.parentScreen.rebuildSoundPackList();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void extractWidgetRenderState(@NotNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTicks) {
        // 1. 通常のリスト内容の描画抽出
        super.extractWidgetRenderState(guiGraphics, mouseX, mouseY, partialTicks);

        // 2. ドラッグ中のエントリを最前面（浮かんでいる状態）で描画
        if (this.draggedEntry != null) {
            int top = (int) (mouseY - this.dragOffsetY);
            int left = this.getRowLeft();
            int width = this.getRowWidth();

            // Matrix3x2fStack では pushMatrix / popMatrix を使用
            guiGraphics.pose().pushMatrix();

            // 影を描く (少し右下にずらして半透明の黒)
            guiGraphics.fill(left + 3, top + 3, left + width + 3, top + this.entryHeight + 3, 0xAA000000);

            // 2D行列での回転・拡大・移動 (Matrix3x2fStack の translate / scale は 2D引数 float x, float y)
            float centerX = left + width / 2.0f;
            float centerY = top + this.entryHeight / 2.0f;

            guiGraphics.pose().translate(centerX, centerY);
            guiGraphics.pose().scale(1.04f, 1.04f);
            guiGraphics.pose().translate(-centerX, -centerY);

            // 背景を少し明るいグレーで塗りつぶす
            guiGraphics.fill(left, top, left + width, top + this.entryHeight, 0xFF3C3C3C);

            // 黄色い枠線を描く (1.21.4では renderOutline ではなく outline)
            guiGraphics.outline(left, top, width, this.entryHeight, 0xFFFFFF00);

            // 中身を描画
            this.draggedEntry.renderDragged(guiGraphics, top, left, width, this.entryHeight, mouseX, mouseY, partialTicks);

            guiGraphics.pose().popMatrix();
        }
    }

    public static class SoundPackEntry extends Entry<SoundPackEntry> {
        private final Minecraft minecraft;
        private final SoundPackList list;
        public final SoundPackInfo packInfo;
        public boolean isCurrentlyActive;

        private static final Identifier CHECKBOX_SELECTED_SPRITE = fromNamespaceAndPath("minecraft", "widget/checkbox_selected");
        private static final Identifier CHECKBOX_UNSELECTED_SPRITE = fromNamespaceAndPath("minecraft", "widget/checkbox");

        public SoundPackEntry(Minecraft mc, SoundPackList list, SoundPackInfo pack) {
            this.minecraft = mc;
            this.list = list;
            this.packInfo = pack;
            updateSelectedStatus();
        }

        public void updateSelectedStatus() {
            this.isCurrentlyActive = this.list.parentScreen.getCurrentWorkingActivePackIds().contains(this.packInfo.getId());
        }

        public SoundPackInfo getPackInfo() {
            return this.packInfo;
        }

        public boolean isCurrentlyActive() {
            return this.isCurrentlyActive;
        }



        public void renderDragged(@NotNull GuiGraphicsExtractor guiGraphics, int top, int left, int width, int height, int mouseX, int mouseY, float partialTicks) {
            renderContent(guiGraphics, top, left, width, height, mouseX, mouseY, true, partialTicks);
        }

        private void renderContent(@NotNull GuiGraphicsExtractor guiGraphics, int top, int left, int width, int height, int mouseX, int mouseY, boolean isHovering, float partialTicks) {
            Identifier iconToRender = this.packInfo.getIconLocation();
            int iconSize = 32;
            int iconX = left + 2;
            int iconY = top + (height - iconSize) / 2;

            if (iconToRender != null) {
                // x2 = iconX + iconSize, y2 = iconY + iconSize で正しく領域を指定
                guiGraphics.blit(iconToRender, iconX, iconY, iconX + iconSize, iconY + iconSize, 0.0F, 1.0F, 0.0F, 1.0F);
                if (this.isCurrentlyActive) {
                    guiGraphics.outline(iconX - 1, iconY - 1, iconSize + 2, iconSize + 2, 0xFFFFFFFF);
                }
            } else {
                Identifier checkboxSprite = this.isCurrentlyActive ? CHECKBOX_SELECTED_SPRITE : CHECKBOX_UNSELECTED_SPRITE;
                int checkY = top + (height - 16) / 2;
                guiGraphics.blit(checkboxSprite, iconX, checkY, iconX + 16, checkY + 16, 0.0F, 1.0F, 0.0F, 1.0F);
            }

            int textLeftOffset = iconX + iconSize + 4;
            Component packName = this.packInfo.getDisplayName();
            int textColor = this.isCurrentlyActive ? 0xFFFFFF00 : 0xFFFFFFFF;

            // テキスト描画 (影ありの場合は true に変更可能)
            guiGraphics.text(this.minecraft.font, packName, textLeftOffset, top + 2, textColor, false);

            Component description = this.packInfo.getDescription();
            if (description != null && !description.getString().isEmpty()) {
                int descColor = 0xFFAAAAAA;
                guiGraphics.text(this.minecraft.font, description, textLeftOffset, top + 2 + this.minecraft.font.lineHeight + 2, descColor, false);
            }
        }



        public @NotNull Component getNarration() {
            return Component.translatable("narrator.select", this.packInfo.getId());
        }

        @Override
        public void extractContent(@NotNull GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, boolean isHovering, float partialTicks) {
            // 座標やサイズを Entry またはリストのメソッドから取得
            int left = this.getContentX(); // または this.getX() / this.list.getRowLeft()
            int top = this.getContentY();  // または this.getY()
            int width = this.getWidth();   // または this.list.getRowWidth()
            int height = this.getHeight();

            if (this.list.getDraggedEntry() == this) {
                // ドラッグ中の元位置は半透明のプレースホルダーにする
                guiGraphicsExtractor.fill(left, top, left + width, top + height, 0x44000000);

                // renderOutline から outline にメソッド名が変更されている点にも注意
                guiGraphicsExtractor.outline(left, top, width, height, 0x44FFFFFF);
                return;
            }

            renderContent(guiGraphicsExtractor, top, left, width, height, mouseX, mouseY, isHovering, partialTicks);
        }
    }
}