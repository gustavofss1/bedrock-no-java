package com.bedrocknojava.bedrockui.screen;

import com.bedrocknojava.bedrockui.mixin.AbstractContainerScreenAccessor;
import com.bedrocknojava.bedrockui.touch.TouchControls;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.RecipeBookCategories;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.RecipeBook;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Inventário e bancada no layout do Bedrock (modo toque):
 * barra de título com X em cima, e o painel de receitas sempre aberto à esquerda, com abas.
 * Tocar numa receita fabrica uma vez e manda o item pro inventário; toque duplo fabrica tudo.
 * Numa receita sem material, o toque mostra na grade como ela é feita.
 * Arraste o dedo no painel para rolar. A caixa de busca em cima procura em todas as abas.
 */
public final class BedrockCraftingPanel {
    public static final int HEADER_H = 18;
    private static final int TAB_W = 24;
    private static final int TAB_H = 26;
    private static final int CELL = 20;
    private static final int COLS = 5;
    private static final int PAD = 6;
    private static final int PANEL_W = TAB_W + PAD + COLS * CELL + PAD + 4;
    private static final int GAP = 4;
    private static final int SEARCH_H = 12;
    private static final int SEARCH_GAP = 3;
    private static final long DOUBLE_TAP_MS = 300;
    private static final long REFRESH_MS = 250;

    private record Tab(RecipeBookCategories category, ItemStack icon, String key) {}

    private static final List<Tab> TABS = List.of(
            new Tab(RecipeBookCategories.CRAFTING_SEARCH, new ItemStack(Blocks.CRAFTING_TABLE), "bedrockui.tab.all"),
            new Tab(RecipeBookCategories.CRAFTING_BUILDING_BLOCKS, new ItemStack(Blocks.BRICKS), "bedrockui.tab.building"),
            new Tab(RecipeBookCategories.CRAFTING_EQUIPMENT, new ItemStack(Items.IRON_SWORD), "bedrockui.tab.equipment"),
            new Tab(RecipeBookCategories.CRAFTING_MISC, new ItemStack(Items.RED_BED), "bedrockui.tab.items"),
            new Tab(RecipeBookCategories.CRAFTING_REDSTONE, new ItemStack(Items.REDSTONE), "bedrockui.tab.redstone"));

    private record Entry(RecipeHolder<?> recipe, ItemStack icon, boolean craftable) {}

    @Nullable private static BedrockCraftingPanel current;

    private final AbstractContainerScreen<?> screen;
    private final RecipeBookMenu<?, ?> menu;
    private final int px, py, ph;
    private final int headerX, headerY, headerW;
    private final Component title;
    private final EditBox search;

    private int tab;
    private int scroll;
    private final List<Entry> entries = new ArrayList<>();
    private long lastRefresh;

    private boolean pressed;
    private double pressY;
    private int pressScroll;
    private boolean dragged;
    @Nullable private RecipeHolder<?> lastTapRecipe;
    private long lastTapTime;

    private BedrockCraftingPanel(AbstractContainerScreen<?> screen, RecipeBookMenu<?, ?> menu, int startX, int top, int totalW) {
        this.screen = screen;
        this.menu = menu;
        this.px = startX;
        this.py = top;
        this.ph = screen.getYSize();
        this.headerX = startX;
        this.headerY = top - HEADER_H - 2;
        this.headerW = totalW;
        this.title = screen instanceof InventoryScreen
                ? Component.translatable("bedrockui.screen.inventory")
                : screen.getTitle();
        Font font = Minecraft.getInstance().font;
        this.search = new EditBox(font, gridX(), py + PAD, COLS * CELL, SEARCH_H, Component.translatable("bedrockui.search"));
        this.search.setMaxLength(50);
        this.search.setHint(Component.translatable("bedrockui.search").withStyle(net.minecraft.ChatFormatting.GRAY));
        this.search.setResponder(text -> {
            scroll = 0;
            refresh();
        });
    }

    // ------------------------------------------------------------------ criação

    /** Monta o layout Bedrock quando o inventário ou a bancada abre (modo toque). */
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        Screen s = event.getScreen();
        String query = "";
        if (current != null && current.screen == s) {
            query = current.search.getValue(); // a tela mudou de tamanho: mantém a busca
            current = null;
        }
        if (!TouchControls.isEnabled()
                || !(s instanceof AbstractContainerScreen<?> acs)
                || !(s instanceof RecipeUpdateListener rul)
                || !(acs.getMenu() instanceof RecipeBookMenu<?, ?> menu)
                || menu.getRecipeBookType() != RecipeBookType.CRAFTING) {
            return;
        }
        int totalW = PANEL_W + GAP + acs.getXSize();
        int top = (s.height - acs.getYSize()) / 2;
        if (s.width < totalW + 4 || top < HEADER_H + 4) {
            return; // tela pequena demais: fica o layout do Java
        }

        // Esconde o livro de receitas do Java e o botão dele.
        RecipeBookComponent book = rul.getRecipeBookComponent();
        if (book.isVisible()) {
            book.toggleVisibility();
        }
        for (GuiEventListener l : List.copyOf(event.getListenersList())) {
            if (l instanceof ImageButton) {
                event.removeListener(l);
            }
        }

        int startX = (s.width - totalW) / 2;
        ((AbstractContainerScreenAccessor) acs).bedrockui$setLeftPos(startX + PANEL_W + GAP);
        BedrockCraftingPanel panel = new BedrockCraftingPanel(acs, menu, startX, top, totalW);
        panel.search.setValue(query);
        current = panel;
        panel.refresh();
    }

    @Nullable
    public static BedrockCraftingPanel get(Object screen) {
        BedrockCraftingPanel p = current;
        return p != null && p.screen == screen ? p : null;
    }

    // ------------------------------------------------------------------ X

    public int closeX(int size) {
        return headerX + headerW - size - 3;
    }

    public int closeY(int size) {
        return headerY + (HEADER_H - size) / 2;
    }

    // ------------------------------------------------------------------ receitas

    private void refresh() {
        Minecraft mc = Minecraft.getInstance();
        lastRefresh = Util.getMillis();
        entries.clear();
        if (mc.player == null) {
            return;
        }
        StackedContents contents = new StackedContents();
        mc.player.getInventory().fillStackedContents(contents);
        menu.fillCraftSlotsStackedContents(contents);
        RecipeBook book = mc.player.getRecipeBook();

        // Com busca, procura em todas as abas (como no Bedrock).
        String query = search.getValue().trim().toLowerCase(Locale.ROOT);
        RecipeBookCategories category = query.isEmpty() ? TABS.get(tab).category() : RecipeBookCategories.CRAFTING_SEARCH;

        List<Entry> craftable = new ArrayList<>();
        List<Entry> missing = new ArrayList<>();
        for (RecipeCollection coll : mc.player.getRecipeBook().getCollection(category)) {
            coll.updateKnownRecipes(book);
            coll.canCraft(contents, menu.getGridWidth(), menu.getGridHeight(), book);
            if (!coll.hasKnownRecipes() || !coll.hasFitting()) {
                continue;
            }
            if (!query.isEmpty() && !matches(coll, query)) {
                continue;
            }
            List<RecipeHolder<?>> ok = coll.getRecipes(true);
            if (!ok.isEmpty()) {
                RecipeHolder<?> r = ok.get(0);
                craftable.add(new Entry(r, r.value().getResultItem(coll.registryAccess()), true));
            } else {
                List<RecipeHolder<?>> fit = coll.getRecipes(false);
                if (!fit.isEmpty()) {
                    RecipeHolder<?> r = fit.get(0);
                    missing.add(new Entry(r, r.value().getResultItem(coll.registryAccess()), false));
                }
            }
        }
        entries.addAll(craftable);
        entries.addAll(missing);
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    /** Algum resultado da coleção tem a busca no nome (ex.: "tábua" acha todas as tábuas). */
    private static boolean matches(RecipeCollection coll, String query) {
        for (RecipeHolder<?> r : coll.getRecipes()) {
            String name = r.value().getResultItem(coll.registryAccess()).getHoverName().getString();
            if (name.toLowerCase(Locale.ROOT).contains(query)) {
                return true;
            }
        }
        return false;
    }

    public boolean isSearchFocused() {
        return search.isFocused();
    }

    /** Teclas vão para a busca enquanto ela está ativa (e não fecham o inventário). */
    public boolean keyPressed(int key, int scan, int mods) {
        if (!search.isFocused()) {
            return false;
        }
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE || key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER) {
            setSearchFocus(false);
        } else {
            search.keyPressed(key, scan, mods);
        }
        return true;
    }

    private void setSearchFocus(boolean focus) {
        search.setFocused(focus);
        if (focus) {
            screen.setFocused(search); // as letras digitadas (charTyped) chegam pela tela
        } else if (screen.getFocused() == search) {
            screen.setFocused(null);
        }
    }

    private int gridX() {
        return px + TAB_W + PAD;
    }

    private int gridY() {
        return py + PAD + SEARCH_H + SEARCH_GAP;
    }

    private int visibleRows() {
        return (ph - 2 * PAD - SEARCH_H - SEARCH_GAP) / CELL;
    }

    private int maxScroll() {
        int rows = (entries.size() + COLS - 1) / COLS;
        return Math.max(0, rows - visibleRows());
    }

    @Nullable
    private Entry entryAt(double x, double y) {
        int gx = gridX();
        int gy = gridY();
        if (x < gx || x >= gx + COLS * CELL || y < gy || y >= gy + visibleRows() * CELL) {
            return null;
        }
        int col = (int) ((x - gx) / CELL);
        int row = (int) ((y - gy) / CELL) + scroll;
        int i = row * COLS + col;
        return i >= 0 && i < entries.size() ? entries.get(i) : null;
    }

    private int tabAt(double x, double y) {
        if (x < px || x >= px + TAB_W) {
            return -1;
        }
        int i = (int) ((y - py - 4) / TAB_H);
        return y >= py + 4 && i >= 0 && i < TABS.size() ? i : -1;
    }

    private boolean inside(double x, double y) {
        boolean inPanel = x >= px && x < px + PANEL_W && y >= py && y < py + ph;
        boolean inHeader = x >= headerX && x < headerX + headerW && y >= headerY && y < headerY + HEADER_H;
        return inPanel || inHeader;
    }

    private void craft(Entry entry, boolean all) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode == null) {
            return;
        }
        if (!entry.craftable()) {
            // Falta material: o servidor responde mostrando a receita "fantasma" na grade
            // (os itens em transparente), para ver como se faz, como no Bedrock.
            mc.gameMode.handlePlaceRecipe(menu.containerId, entry.recipe(), false);
            return;
        }
        // Coloca os ingredientes na grade (o servidor faz isso) e pega o resultado com "shift+clique".
        // Os pacotes chegam ao servidor em ordem, então não precisa esperar a resposta.
        mc.gameMode.handlePlaceRecipe(menu.containerId, entry.recipe(), all);
        Slot result = menu.getSlot(menu.getResultSlotIndex());
        ((AbstractContainerScreenAccessor) screen).bedrockui$slotClicked(result, result.index, 0, ClickType.QUICK_MOVE);
        lastRefresh = 0;
    }

    // ------------------------------------------------------------------ entrada

    public boolean press(double x, double y) {
        boolean onSearch = search.isMouseOver(x, y);
        if (onSearch != search.isFocused()) {
            setSearchFocus(onSearch);
        }
        if (onSearch) {
            search.mouseClicked(x, y, 0); // posiciona o cursor
            pressed = true;
            dragged = false;
            pressY = y;
            pressScroll = scroll;
            return true;
        }
        if (!inside(x, y)) {
            return false;
        }
        pressed = true;
        dragged = false;
        pressY = y;
        pressScroll = scroll;
        return true;
    }

    public boolean drag(double x, double y) {
        if (!pressed) {
            return false;
        }
        if (Math.abs(y - pressY) > 4) {
            dragged = true;
        }
        if (dragged) {
            scroll = Mth.clamp(pressScroll + (int) Math.round((pressY - y) / CELL), 0, maxScroll());
        }
        return true;
    }

    public boolean release(double x, double y) {
        if (!pressed) {
            return false;
        }
        pressed = false;
        if (dragged) {
            return true;
        }
        int t = tabAt(x, y);
        if (t >= 0) {
            if (t != tab || !search.getValue().isEmpty()) {
                tab = t;
                scroll = 0;
                search.setValue(""); // tocar numa aba sai da busca (o responder já atualiza)
                refresh();
            }
            return true;
        }
        Entry e = entryAt(x, y);
        if (e != null) {
            long now = Util.getMillis();
            boolean doubleTap = e.recipe() == lastTapRecipe && now - lastTapTime < DOUBLE_TAP_MS;
            craft(e, doubleTap);
            lastTapRecipe = doubleTap ? null : e.recipe();
            lastTapTime = now;
        }
        return true;
    }

    // ------------------------------------------------------------------ desenho

    /** Fundo: barra de título e painel (antes do fundo do Java). */
    public void renderBackground(GuiGraphics g) {
        Font font = Minecraft.getInstance().font;
        // Barra de título.
        BedrockStyle.panel(g, headerX, headerY, headerW, HEADER_H);
        g.drawString(font, title, headerX + (headerW - font.width(title)) / 2, headerY + 5, 0xFF3F3F3F, false);

        // Abas (a selecionada "encosta" no painel).
        for (int i = 0; i < TABS.size(); i++) {
            int ty = py + 4 + i * TAB_H;
            boolean sel = i == tab;
            BedrockStyle.tab(g, px, ty, TAB_W + (sel ? 4 : 0), TAB_H - 2, sel);
        }
        // Painel das receitas.
        BedrockStyle.panel(g, px + TAB_W, py, PANEL_W - TAB_W, ph);
    }

    /** Ícones e receitas (por cima de tudo). */
    public void render(GuiGraphics g, int mouseX, int mouseY) {
        if (Util.getMillis() - lastRefresh > REFRESH_MS) {
            refresh();
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;

        // Cobre a emenda entre a aba selecionada e o painel.
        int sy = py + 4 + tab * TAB_H;
        g.fill(px + TAB_W - 1, sy + 1, px + TAB_W + 2, sy + TAB_H - 3, BedrockStyle.BG);

        for (int i = 0; i < TABS.size(); i++) {
            int ty = py + 4 + i * TAB_H;
            g.renderItem(TABS.get(i).icon(), px + 4, ty + (TAB_H - 2 - 16) / 2);
        }

        int gx = gridX();
        int gy = gridY();
        int rows = visibleRows();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < COLS; c++) {
                int i = (r + scroll) * COLS + c;
                int cx = gx + c * CELL;
                int cy = gy + r * CELL;
                if (i >= entries.size()) {
                    BedrockStyle.slot(g, cx + 1, cy + 1, BedrockStyle.SLOT_EMPTY);
                    continue;
                }
                Entry e = entries.get(i);
                BedrockStyle.slot(g, cx + 1, cy + 1, e.craftable() ? BedrockStyle.SLOT_OK : BedrockStyle.SLOT_MISSING);
                g.renderItem(e.icon(), cx + 2, cy + 2);
                g.renderItemDecorations(font, e.icon(), cx + 2, cy + 2);
            }
        }

        search.render(g, mouseX, mouseY, 0);
        if (entries.isEmpty() && !search.getValue().isBlank()) {
            Component none = Component.translatable("bedrockui.search.none");
            g.drawString(font, none, gx + (COLS * CELL - font.width(none)) / 2, gy + 4, 0xFF3F3F3F, false);
        }

        // Barrinha de rolagem.
        int max = maxScroll();
        if (max > 0) {
            int trackX = gx + COLS * CELL + 1;
            int trackH = rows * CELL;
            int barH = Math.max(10, trackH * rows / (rows + max));
            int barY = gy + (trackH - barH) * scroll / max;
            g.fill(trackX, gy, trackX + 3, gy + trackH, 0xFF555555);
            g.fill(trackX, barY, trackX + 3, barY + barH, 0xFFEEEEEE);
        }

        // Nome do item / da aba.
        if (!pressed || !dragged) {
            Entry hover = entryAt(mouseX, mouseY);
            int t = tabAt(mouseX, mouseY);
            if (hover != null) {
                g.renderTooltip(font, hover.icon(), mouseX, mouseY);
            } else if (t >= 0) {
                g.renderTooltip(font, Component.translatable(TABS.get(t).key()), mouseX, mouseY);
            }
        }
    }
}
