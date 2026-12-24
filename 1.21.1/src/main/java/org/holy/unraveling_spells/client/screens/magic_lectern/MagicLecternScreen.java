package org.holy.unraveling_spells.client.screens.magic_lectern;

import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import io.redspace.ironsspellbooks.util.TooltipsUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.holy.unraveling_spells.Unraveling_spells;
import org.holy.unraveling_spells.block.magic_lectern.MagicLecternMenu;
import org.holy.unraveling_spells.block.magic_lectern.MagicLecternTile;
import org.holy.unraveling_spells.capability.SpellLearningHelper;
import org.holy.unraveling_spells.capability.school.PlayerSchool;
import org.holy.unraveling_spells.capability.spell.PlayerSpell;
import org.holy.unraveling_spells.client.buttons.*;
import org.holy.unraveling_spells.client.components.ScrollableTextArea;
import org.holy.unraveling_spells.compat.AnimationCompat;
import org.holy.unraveling_spells.config.ClientConfiguration;
import org.holy.unraveling_spells.config.Configuration;
import org.holy.unraveling_spells.config.SpellConflictManager;
import org.holy.unraveling_spells.config.SpellLearnedManager;
import org.holy.unraveling_spells.config.SchoolGroupManager;
import org.holy.unraveling_spells.util.ExperienceUtils;
import org.holy.unraveling_spells.network.ModMessages;
import org.holy.unraveling_spells.network.packet.RequestSyncPacket;
import org.holy.unraveling_spells.network.packet.SchoolC2SPacket;
import org.holy.unraveling_spells.registries.utsItemRegistry;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

public class MagicLecternScreen extends AbstractContainerScreen<MagicLecternMenu> {
    public static final ResourceLocation TEXTURE_BG = ResourceLocation.fromNamespaceAndPath("unraveling_spells", "textures/gui/magic_lectern_gui.png");
    public static final ResourceLocation TEXTURE_BUTTONS = ResourceLocation.fromNamespaceAndPath("unraveling_spells", "textures/gui/buttons.png");

    boolean isDevEnabled = false;
    MagicLecternTile blockEntity;
    public static final int FONT_COLOR = 0xD9CAD5;
    public static final int FONTDISABLED_COLOR = 0x786D76;

    int panelWidth, panelHeight, left, top, centerX, centerY;
    private boolean isSyncing, isSyncingCommonConfig, isSyncingSchools, isSyncingSpells, isSyncingSchoolGroups, isInitialized = false;

    private LearningTab activeLearningTab = LearningTab.SCHOOLS;
    private Enum<ClientConfiguration.GUItype> guiType = ClientConfiguration.GUI_TYPE.get();
    private int total_player_xp = 0;
    private Component hoveredNameTooltip;

    //************* SCHOOL *************
    private int currentIndex = 0;
    private int points = 0;
    final int SCHOOLS_VISIBLE_COUNT = 3;
    private final SchoolGroupManager groups = new SchoolGroupManager();
    private List<SchoolType> schoolTypes = new ArrayList<>();
    private final List<SchoolEntry> schoolEntries = new ArrayList<>();
    private final List<SpecialButton> trainingSchoolButtons = new ArrayList<>();
    private Set<ResourceLocation> selectedSchools = new CopyOnWriteArraySet<>();
    private Set<ResourceLocation> learnedSchools = new CopyOnWriteArraySet<>();
    private final List<ResourceLocation> syncedSchoolIds = new ArrayList<>();
    SchoolEntry schoolDetailed;
    int schoolDetailsScrollRows;
    private boolean draggingSchoolDetailsScrollbar;
    private final int DETAILS_WINDOW_WIDTH = 250;
    private final int DETAILS_WINDOW_HEIGHT = 120;

    final int SCHOOLBUTTON_WIDTH = 64;
    final int SCHOOLBUTTON_HEIGHT = 80;
    final int SCHOOLBUTTON_GAP = 4;
    final int SCHOOLBUTTON_STEP = SCHOOLBUTTON_WIDTH + SCHOOLBUTTON_GAP;
    boolean schoolListAnimating;
    boolean schoolDetailsWindowOpen;
    boolean schoolDetailsWindowClosing;
    float schoolDetailsWindowProgress;

    //***************************************

    //************** SPELLS *****************
    private List<AbstractSpell> allSpells = new ArrayList<>();
    private Set<ResourceLocation> learnedSpells = new CopyOnWriteArraySet<>();
    private final List<ResourceLocation> syncedSpellIds = new ArrayList<>();
    AbstractSpell currentSpell = null;
    SchoolEntry currentSchool = null;
    int currentSpellPage = 0;
    final List<SpellButton> visibleSpellButtons = new ArrayList<>();
    ArrowButton previousSpellPageButton;
    ArrowButton nextSpellPageButton;
    ArrowButton previousSchoolSwitchButton;
    ArrowButton nextSchoolSwitchButton;
    HoldSpellLearnButton learnSpellButton;
    SchoolEntry pendingSchool;
    SpellListTransition spellListTransition = SpellListTransition.NONE;
    float schoolPanelYOffset;
    float spellTabContentAlpha = 1.0f;
    ScrollableTextArea spellTextArea;
    private SpellInfoTab activeSpellInfoTab = SpellInfoTab.DESCRIPTION;
    private AbstractSpell spellTextAreaSource;
    private SpellInfoTab spellTextAreaTabSource;
    private boolean spellTextAreaShiftSource;
    private boolean isSpellTooltipActive = false;

    static final int SPELLS_PER_PAGE = 10;
    static final int SPELL_BUTTON_SIZE = 20;
    static final int SPELL_LIST_ANIMATION_OFFSET = 10;
    static final float SPELL_LIST_ANIMATION_DURATION = 0.2f;
    static final float SPELL_LIST_FADE_DURATION = 0.20f;
    static final float SPELL_ARROW_FADE_DURATION = 0.24f;
    static int SPELL_PANEL_WIDTH = 184;
    static final int SPELL_PANEL_HEIGHT = 108;
    static final int SPELL_INFO_X_OFFSET = 28;
    static final int SPELL_INFO_Y_OFFSET = 48;
    static final String SPELL_CONFLICT_LINK_PREFIX = "unraveling_spells:open_spell/";
    //***************************************

    private static final int QUESTION_WINDOW_WIDTH = 240;
    private static final int QUESTION_WINDOW_HEIGHT = 150;
    boolean questionWindowOpen;
    boolean questionWindowClosing;
    float questionWindowProgress;
    ScrollableTextArea questionTextArea;

    private final MagicLecternAnims anims = new MagicLecternAnims(this);
    private final MagicLecternParticles particles = new MagicLecternParticles(this);

    // the important part is do not touch!!!
    public static void blitNineSliced(GuiGraphics guiGraphics, ResourceLocation texture, int x, int y, int width, int height, int leftBorder, int rightBorder, int topBorder, int bottomBorder, int sourceWidth, int sourceHeight, int sourceX, int sourceY) {
        int left = Math.min(leftBorder, width / 2);
        int right = Math.min(rightBorder, width / 2);
        int top = Math.min(topBorder, height / 2);
        int bottom = Math.min(bottomBorder, height / 2);
        int middleWidth = Math.max(0, width - left - right);
        int middleHeight = Math.max(0, height - top - bottom);
        int sourceMiddleWidth = Math.max(0, sourceWidth - leftBorder - rightBorder);
        int sourceMiddleHeight = Math.max(0, sourceHeight - topBorder - bottomBorder);

        blitRegion(guiGraphics, texture, x, y, left, top, sourceX, sourceY, leftBorder, topBorder);
        blitRegion(guiGraphics, texture, x + left, y, middleWidth, top, sourceX + leftBorder, sourceY, sourceMiddleWidth, topBorder);
        blitRegion(guiGraphics, texture, x + width - right, y, right, top, sourceX + sourceWidth - rightBorder, sourceY, rightBorder, topBorder);
        blitRegion(guiGraphics, texture, x, y + top, left, middleHeight, sourceX, sourceY + topBorder, leftBorder, sourceMiddleHeight);
        blitRegion(guiGraphics, texture, x + left, y + top, middleWidth, middleHeight, sourceX + leftBorder, sourceY + topBorder, sourceMiddleWidth, sourceMiddleHeight);
        blitRegion(guiGraphics, texture, x + width - right, y + top, right, middleHeight, sourceX + sourceWidth - rightBorder, sourceY + topBorder, rightBorder, sourceMiddleHeight);
        blitRegion(guiGraphics, texture, x, y + height - bottom, left, bottom, sourceX, sourceY + sourceHeight - bottomBorder, leftBorder, bottomBorder);
        blitRegion(guiGraphics, texture, x + left, y + height - bottom, middleWidth, bottom, sourceX + leftBorder, sourceY + sourceHeight - bottomBorder, sourceMiddleWidth, bottomBorder);
        blitRegion(guiGraphics, texture, x + width - right, y + height - bottom, right, bottom, sourceX + sourceWidth - rightBorder, sourceY + sourceHeight - bottomBorder, rightBorder, bottomBorder);
    }

    private static void blitRegion(GuiGraphics guiGraphics, ResourceLocation texture, int x, int y, int width, int height, int sourceX, int sourceY, int sourceWidth, int sourceHeight) {
        if (width <= 0 || height <= 0 || sourceWidth <= 0 || sourceHeight <= 0) {
            return;
        }
        guiGraphics.blit(texture, x, y, width, height, sourceX, sourceY, sourceWidth, sourceHeight, 256, 256);
    }

    private enum LearningTab {
        SCHOOLS,
        SPELLS,
        PLAYERINFO,
        DEVELOPER
    }

    enum SpellListTransition {
        NONE,
        EXITING,
        ENTERING
    }

    static record SchoolEntry(ResourceLocation id, SchoolType school, SchoolGroupManager.SchoolGroup group) {
        boolean isGroup() {
            return group != null;
        }

        Set<ResourceLocation> memberSchoolIds() {
            return group == null ? Set.of(id) : group.schools();
        }

        Component displayName() {
            return group == null ? school.getDisplayName() : SchoolGroupManager.getNameComponent(group.nameKey());
        }
    }

    private enum SpellInfoTab {
        DESCRIPTION,
        CHARACTERISTICS,
        CONFLICTS
    }

    public MagicLecternScreen(MagicLecternMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 288;
        this.imageHeight = 160;
    }

    public void setTotalPlayerXP(int total_player_xp) {
        this.total_player_xp = total_player_xp;
    }

    private boolean isConfigXPType() {
        return Configuration.getSchoolPriceType() == Configuration.LearnType.XP;
    }

    private boolean isConfigPointsType() {
        return Configuration.getSchoolPriceType() == Configuration.LearnType.POINTS;
    }

    private boolean isConfigStandardType() {
        return Configuration.getSchoolPriceType() == Configuration.LearnType.STANDARD;
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        questionWindowOpen = false;
        schoolDetailed = null;
        schoolDetailsWindowOpen = false;
        activeSpellInfoTab = SpellInfoTab.DESCRIPTION;
        spellTextAreaSource = null;
        spellTextAreaTabSource = null;
        spellTextAreaShiftSource = false;

        anims.init();

        this.inventoryLabelY-= 1000;
        this.blockEntity = getMenu().blockEntity;

        panelWidth = 288;
        panelHeight = 160;

        left = (this.width - 288) / 2;
        top = (this.height - 160) / 2;
        centerX = left + (panelWidth / 2);
        centerY = top + (panelHeight / 2);

        spellTextArea = new ScrollableTextArea(font,
                getSpellInfoX(), getSpellInfoY(),
                getSpellInfoWidth(), getSpellInfoHeight(),
                FONT_COLOR);

        questionTextArea = new ScrollableTextArea(font,
                getQuestionWindowX() + 12,
                getQuestionWindowY() + 32,
                QUESTION_WINDOW_WIDTH - 24,
                QUESTION_WINDOW_HEIGHT - 42,
                FONT_COLOR);
        questionTextArea.setText(Component.translatable("ui.unraveling_spells.question.text"));

        refreshSchoolTypesFromConfig();
        allSpells.clear();
        allSpells.addAll(SpellRegistry.getEnabledSpells());

        SPELL_PANEL_WIDTH = (guiType.equals(ClientConfiguration.GUItype.CLASSIC)) ? 184 : 256;

        startSync();
    }

    @Override
    public void removed() {
        anims.removed();
        particles.reset();
        super.removed();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
        hoveredNameTooltip = null;
        anims.render(guiGraphics, mouseX, mouseY, ticks);
        super.render(guiGraphics, mouseX, mouseY, ticks);

        if (isSyncing) {
            guiGraphics.drawCenteredString(font, "Synchronization...",
                    centerX,
                    centerY - 3, FONT_COLOR);
        }

        renderSpellLearningFill(guiGraphics);
        //renderSpellLearningCostTooltip(guiGraphics, mouseX, mouseY);
        if (!isSyncing) {
            particles.renderParticles(guiGraphics);
        }

        if (schoolDetailsWindowOpen) {
            renderSchoolDetailsWindow(guiGraphics, mouseX, mouseY);
        }

        if (questionWindowOpen) {
            renderQuestionWindow(guiGraphics, mouseX, mouseY);
        }

        if (hoveredNameTooltip != null && !schoolDetailsWindowOpen && !questionWindowOpen) {
            if (isSpellTooltipActive) {
                ItemStack itemStack = SpellLearningHelper.isEldritchSpell(currentSpell) ?
                        new ItemStack(ItemRegistry.ELDRITCH_PAGE.get()) : new ItemStack(utsItemRegistry.SPELL_SCROLL.get());
                ResourceLocation resource = BuiltInRegistries.ITEM.getKey(itemStack.getItem()).withPath(path -> "textures/item/" + path + ".png");
                renderModTooltip(guiGraphics, mouseX, mouseY, hoveredNameTooltip, resource, 16);
            } else {
                renderModTooltip(guiGraphics, mouseX, mouseY, hoveredNameTooltip);
            }
        }

        if (isDevEnabled) {
            guiGraphics.drawString(font, "total_player_xp : "+total_player_xp, 0, 0, FONT_COLOR, true);
            guiGraphics.drawString(font, "learnedSchools : "+learnedSchools.size()+" "+learnedSchools, 0, 8, FONT_COLOR, true);
            guiGraphics.drawString(font, "selectedSchools : "+selectedSchools.size(), 0, 16, FONT_COLOR, true);
            guiGraphics.drawString(font, "costPoints : "+ points, 0, 24, FONT_COLOR, true);
            guiGraphics.drawString(font, "remainingSchoolSlots : "+ getRemainingSchoolSlots(), 0, 32, FONT_COLOR, true);
            guiGraphics.drawString(font, "learnedEligibleSchoolCount : "+ getLearnedEligibleSchoolCount(), 0, 40, FONT_COLOR, true);

            guiGraphics.drawString(font, "school_price_type : "+Configuration.getSchoolPriceType(), 0, 50, FONT_COLOR, true);
            guiGraphics.drawString(font, "school_xp_allow_bulk_learning : "+Configuration.isSchoolXpBulkLearningAllowed(), 0, 58, FONT_COLOR, true);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (schoolDetailsWindowOpen) {
            if (button == 0 && getSchoolDetailsMaxScrollRows(schoolDetailed) > 0
                    && isInsideSchoolDetailsScrollbar(mouseX, mouseY)) {
                draggingSchoolDetailsScrollbar = true;
                updateSchoolDetailsScrollFromMouse(mouseY);
                return true;
            }
            if (button == 0 && (isSchoolDetailsCloseButtonHovered(mouseX, mouseY)
                    || !isInsideSchoolDetailsWindow(mouseX, mouseY))) {
                anims.closeSchoolDetails();
            }
            return true;
        }
        if (questionWindowOpen) {
            if (button == 0 && (isQuestionCloseButtonHovered(mouseX, mouseY)
                    || !isInsideQuestionWindow(mouseX, mouseY))) {
                anims.closeQuestionWindow();
            }
            if (!questionWindowClosing && questionTextArea != null) {
                questionTextArea.mouseClicked(mouseX, mouseY, button);
            }
            return true;
        }
        if (isSpellTextAreaAvailable()) {
            if (button == 0 && openClickedConflictSpell(mouseX, mouseY)) {
                return true;
            }
            if (spellTextArea.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (schoolDetailsWindowOpen) {
            draggingSchoolDetailsScrollbar = false;
            return true;
        }
        if (questionWindowOpen) {
            if (questionTextArea != null) questionTextArea.mouseReleased(button);
            return true;
        }
        if (isSpellTextAreaAvailable() && spellTextArea.mouseReleased(button)) {
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (schoolDetailsWindowOpen) {
            if (isInsideSchoolDetailsSpellViewport(mouseX, mouseY)
                    && getSpellsForSchoolEntry(schoolDetailed).size() > getSchoolDetailsVisibleSpellCount()) {
                int maxScroll = getSchoolDetailsMaxScrollRows(schoolDetailed);
                schoolDetailsScrollRows = Math.max(0, Math.min(maxScroll,
                        schoolDetailsScrollRows + (scrollY < 0 ? 1 : -1)));
            }
            return true;
        }
        if (questionWindowOpen) {
            if (questionTextArea != null) questionTextArea.mouseScrolled(mouseX, mouseY, scrollY);
            return true;
        }
        if (isSpellTextAreaAvailable() && spellTextArea.mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (schoolDetailsWindowOpen) {
            if (draggingSchoolDetailsScrollbar && button == 0) {
                updateSchoolDetailsScrollFromMouse(mouseY);
            }
            return true;
        }
        if (questionWindowOpen) {
            if (questionTextArea != null) questionTextArea.mouseDragged(mouseX, mouseY, button);
            return true;
        }
        if (isSpellTextAreaAvailable() && spellTextArea.mouseDragged(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (schoolDetailsWindowOpen) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                anims.closeSchoolDetails();
            }
            return true;
        }
        if (questionWindowOpen) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                anims.closeQuestionWindow();
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float ticks, int mouseX, int mouseY) {
        guiGraphics.blit(TEXTURE_BG, (this.width - 288) / 2, (this.height - 160) / 2,
                0, 0, 288, 160, 288, 160);

        if (!isSyncing) {
            if (activeLearningTab == LearningTab.SCHOOLS) {
                renderSchoolsTab(guiGraphics, mouseX, mouseY, ticks);
            } else if (activeLearningTab == LearningTab.SPELLS){
                renderSpellsTab(guiGraphics, mouseX, mouseY, ticks);
            } else if (activeLearningTab == LearningTab.PLAYERINFO) {
                renderPlayerTab(guiGraphics, mouseX, mouseY, ticks);
            }
        }
    }

    //
    // SCHOOL TAB ********************************************************
    //

    void learningSchoolsTab() {
        learningSchoolsTab(false);
    }

    void learningSchoolsTab(boolean allowAnimation) {
        activeLearningTab = LearningTab.SCHOOLS;
        clearWidgets();
        trainingSchoolButtons.clear();
        particles.clearSchoolParticles();
        learnSpellButton = null;
        anims.resetSchoolButtonAnimation();

        int schoolCount = schoolEntries.size();
        int visibleSchoolCount = Math.min(SCHOOLS_VISIBLE_COUNT, schoolCount - currentIndex);
        int lastSchoolButtonX = visibleSchoolCount > 0 ? getSchoolButtonX(visibleSchoolCount - 1) : 0;
        boolean animateSchoolButtons = allowAnimation && AnimationCompat.isEnabled() && visibleSchoolCount > 0;

        for (int i = 0; i < SCHOOLS_VISIBLE_COUNT; i++) {
            int schoolIndex = currentIndex + i;
            SchoolEntry entry = schoolIndex < schoolEntries.size() ? schoolEntries.get(schoolIndex) : null;
            SchoolType school = entry == null ? null : entry.school();

            final int buttonIndex = i;
            final Button[] detailsButtonRef = new Button[1];
            final int BUTTON_X = getSchoolButtonX(i);
            final int BUTTON_START_X = animateSchoolButtons && entry != null ? lastSchoolButtonX : BUTTON_X;
            final int BUTTON_BASE_Y = centerY - (SCHOOLBUTTON_HEIGHT / 2);
            final int BUTTON_SELECTED_Y = BUTTON_BASE_Y - 5;
            final int BUTTON_Y = entry != null && selectedSchools.contains(entry.id()) ? BUTTON_SELECTED_Y : BUTTON_BASE_Y;

            SpecialButton schoolButton = new SpecialButton(BUTTON_START_X, BUTTON_Y, SCHOOLBUTTON_WIDTH, SCHOOLBUTTON_HEIGHT) {
                @Override
                public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
                    super.renderWidget(guiGraphics, mouseX, mouseY, ticks);

                    particles.renderSchoolButtonParticles(guiGraphics, buttonIndex,
                            getX(), getY(), getWidth(), getHeight(),
                            entry != null && isSchoolChoiceLearned(entry));

                    if (entry == null) return;

                    String displayText = getSchoolName(entry, 10);
                    String fullName = entry.displayName().getString();
                    int titleY = getY() + 12;
                    if (displayText.length() < fullName.length()
                            && mouseX >= getX() + 4 && mouseX < getX() + getWidth() - 4
                            && mouseY >= titleY && mouseY < titleY + font.lineHeight) {
                        hoveredNameTooltip = entry.displayName();
                    }

                    AnimationCompat.AnimEffect titleEffect = isSchoolContains()
                            ? AnimationCompat.AnimEffect.turbulence(0.3f, 1f)
                            : null;
                    AnimationCompat.drawText(guiGraphics, font, displayText,
                            getX() + (getWidth() - font.width(displayText)) / 2,
                            getY() + 12,
                            getTitleColor(),
                            true,
                            titleEffect);

                    if (isConfigPointsType()) {
                        for(int n = 0; n < 3; n++) {
                            int cost = Configuration.getSchoolPointsCost(entry.id());

                            if (cost >= n+1) guiGraphics.blit(TEXTURE_BUTTONS, getX() + 17 + ((9 + 2)*n), getY() + 66, 240, 48, 9, 9);
                            else guiGraphics.blit(TEXTURE_BUTTONS, getX() + 17 + ((9 + 2)*n), getY() + 66, 240, 32, 9, 9);
                        }
                    }

                    renderSchoolIcon(guiGraphics, entry, getX() + 16, getY() + 25);
                    guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
                }

                @Override
                public void onPress() {
                    if (entry == null) return;
                    ResourceLocation schoolId = entry.id();
                    if (schoolListAnimating || isSchoolChoiceLearned(entry)) return;
                    if (!selectedSchools.contains(schoolId)
                            && !isConfigPointsType()
                            && getRemainingSchoolSlots() <= 0) return;

                    if (isSchoolContains()) {
                        selectedSchools.remove(schoolId);

                        if (isConfigPointsType()) points -= Configuration.getSchoolPointsCost(schoolId);

                        anims.animButtonYTo(this, BUTTON_BASE_Y);
                        anims.animButtonYTo(detailsButtonRef[0], BUTTON_BASE_Y + 25);
                    } else if (isConfigXPType()) {
                        if ((!Configuration.isSchoolXpBulkLearningAllowed() && !selectedSchools.isEmpty())
                                || getRemainingSchoolSlots() <= 0) return;
                        selectedSchools.add(schoolId);
                        anims.animButtonYTo(this, BUTTON_SELECTED_Y);
                        anims.animButtonYTo(detailsButtonRef[0], BUTTON_SELECTED_Y + 25);
                    } else if (isConfigPointsType()) {
                        if (Configuration.getSchoolPointsCost(schoolId) > getRemainingStudyPoints()) return;
                        selectedSchools.add(schoolId);
                        points += Configuration.getSchoolPointsCost(schoolId);
                        anims.animButtonYTo(this, BUTTON_SELECTED_Y);
                        anims.animButtonYTo(detailsButtonRef[0], BUTTON_SELECTED_Y + 25);
                    } else {
                        if (getRemainingSchoolSlots() <= 0) return;
                        selectedSchools.add(schoolId);
                        anims.animButtonYTo(this, BUTTON_SELECTED_Y);
                        anims.animButtonYTo(detailsButtonRef[0], BUTTON_SELECTED_Y + 25);
                    }
                }

                @Override
                public boolean isMouseOver(double mouseX, double mouseY) {
                    Button detailsButton = detailsButtonRef[0];
                    if (detailsButton != null && detailsButton.isMouseOver(mouseX, mouseY)) {
                        return false;
                    }
                    return super.isMouseOver(mouseX, mouseY);
                }

                @Override
                public boolean mouseClicked(double mouseX, double mouseY, int button) {
                    Button detailsButton = detailsButtonRef[0];
                    if (detailsButton != null && detailsButton.isMouseOver(mouseX, mouseY)) {
                        return false;
                    }
                    return super.mouseClicked(mouseX, mouseY, button);
                }

                @Override
                public boolean isSchoolContains() {
                    return entry != null && selectedSchools.contains(entry.id());
                }

                @Override
                public boolean isSchoolLearned() {
                    return entry != null && isSchoolChoiceLearned(entry);
                }

                @Override
                public boolean isActive() {
                    return entry != null && !isSchoolLearned() && canSelectSchool(entry.id());
                }

                @Override
                public boolean isEmpty() {
                    return entry == null;
                }
            };
            schoolButton.active = entry != null
                    && !isSchoolChoiceLearned(entry)
                    && canSelectSchool(entry.id());
            trainingSchoolButtons.add(schoolButton);

            Button detailsButton = new Button(new Button.Builder(Component.literal(""), button1 -> {})
                    .pos(schoolButton.getX() + 16, schoolButton.getY() + 25)
                    .size(32, 38)) {
                @Override
                protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
                    guiGraphics.setColor(1.0f, 1.0f, 1.0f, this.alpha);

                    if (isMouseOver(mouseX,mouseY)) guiGraphics.blit(ResourceLocation.fromNamespaceAndPath("unraveling_spells", "textures/gui/icons/schools/details.png"),
                            getX()-1, getY()-1, 0, 0, 34, 40, 34, 40);
                    guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
                }

                @Override
                public boolean isMouseOver(double mouseX, double mouseY) {
                    return mouseX >= getX() && mouseX < getX() + getWidth()
                            && mouseY >= getY() && mouseY < getY() + getHeight();
                }

                @Override
                public void onPress() {
                    if (entry != null) anims.openSchoolDetails(entry);
                }
            };
            detailsButton.visible = entry != null;
            detailsButton.active = entry != null;
            detailsButtonRef[0] = detailsButton;

            if (animateSchoolButtons) {
                schoolButton.setAlpha(0.0f);
                detailsButton.setAlpha(0.0f);
                anims.addSchoolButtonAnimation(
                        schoolButton,
                        detailsButton,
                        BUTTON_X,
                        BUTTON_X + 16);
            }

            addRenderableWidget(schoolButton);
            addRenderableWidget(detailsButton);
        }

        ArrowButton nextButton = new ArrowButton(
                Math.round(centerX + (SCHOOLBUTTON_STEP * ((float) SCHOOLS_VISIBLE_COUNT / 2))) - (SCHOOLBUTTON_GAP+9) + 10,
                centerY - 5, "right") {
            @Override
            public void onPress() {
                if (!schoolListAnimating && isActive()) {
                    currentIndex += SCHOOLS_VISIBLE_COUNT;
                    clearWidgets();
                    learningSchoolsTab(!Screen.hasShiftDown());
                }
            }

            @Override
            public boolean isActive() {
                return !schoolListAnimating
                        && currentIndex + SCHOOLS_VISIBLE_COUNT < schoolEntries.size();
            }
        };

        ArrowButton backButton = new ArrowButton(
                Math.round(centerX - (SCHOOLBUTTON_STEP * ((float) SCHOOLS_VISIBLE_COUNT / 2))) - 10,
                centerY - 5, "left") {
            @Override
            public void onPress() {
                if (!schoolListAnimating && isActive()) {
                    currentIndex -= SCHOOLS_VISIBLE_COUNT;
                    if (currentIndex < 0) currentIndex = 0;
                    clearWidgets();
                    learningSchoolsTab(!Screen.hasShiftDown());
                }
            }

            @Override
            public boolean isActive() {
                return !schoolListAnimating && currentIndex > 0;
            }
        };

        ClassicButton confirmButton = new HoldConfirmButton(
                centerX - (128/2), top + panelHeight - 30,
                128, 18, Component.translatable(String.format("ui.unraveling_spells.button.need",
                getRemainingSchoolSlots()))) {
            @Override
            public boolean isActive() {
                if (selectedSchools.isEmpty()) return false;
                if (isConfigStandardType()) {
                    return selectedSchools.size() == getUnselectedSchoolSlotCount();
                }
                if (isConfigPointsType()) {
                    return canCompletePointsSelection();
                }
                if (isConfigXPType()) {
                    if (!Configuration.isSchoolXpBulkLearningAllowed() && selectedSchools.size() != 1) return false;
                    if (Configuration.isSchoolXpMaxSchoolsLimitEnabled()
                            && selectedSchools.size() > getSchoolSelectionLimit() - getLearnedEligibleSchoolCount()) return false;
                    return getMinecraft().player != null
                            && getMinecraft().player.experienceLevel >= Configuration.getXpMinimumLevel()
                            && getCurrentPlayerTotalXP() >= xpCostSchools();
                } else {
                    return true;
                }
            }

            @Override
            public boolean isHidden() {
                return isConfigPointsType() && (selectedSchools.isEmpty() || !canCompletePointsSelection());
            }

            @Override
            protected boolean canStartHolding() {
                return !schoolListAnimating;
            }

            @Override
            protected void onConfirmed() {
                List<ResourceLocation> selectedSchoolsList = new ArrayList<>(selectedSchools);
                ModMessages.sendToServer(new SchoolC2SPacket(selectedSchoolsList));
            }

            @Override
            public String getTitle() {
                if (isConfigStandardType()) {
                    if (isActive()) {
                        if (Screen.hasShiftDown()) {
                            return Component.translatable("ui.unraveling_spells.button.done").getString();
                        }
                        return Component.translatable("ui.unraveling_spells.button.hold").getString();
                    }
                    return String.format(Component.translatable("ui.unraveling_spells.button.need").getString(),
                            getRemainingSchoolSlots());
                } else if (isConfigPointsType()) {
                    if (isActive()) return Component.translatable("ui.unraveling_spells.button.hold").getString();
                    return Component.translatable("ui.unraveling_spells.button.need",
                            getRemainingStudyPoints()).getString();
                } else {
                    if(Screen.hasShiftDown()) {
                        int xpCost = xpCostSchools();
                        String costText = String.format(
                                Component.translatable("ui.unraveling_spells.button.cost_exp").getString(),
                                xpCost);
                        if (getMinecraft().player == null) return costText;

                        ExperienceUtils.XpCostBreakdown breakdown = ExperienceUtils.getCostBreakdown(
                                getMinecraft().player,
                                xpCost);
                        return costText + String.format(" (%d.%d lvl)",
                                breakdown.levels(), breakdown.points());
                    }
                    if (getCurrentPlayerTotalXP() >= xpCostSchools()) {
                        return Component.translatable("ui.unraveling_spells.button.hold").getString();
                    } else {
                        return Component.translatable("ui.unraveling_spells.button.not_enough").getString();
                    }
                }
            }
        };

        addRenderableWidget(nextButton);
        addRenderableWidget(backButton);
        if (isConfigStandardType()) {
            if (getRemainingSchoolSlots() > 0 || !selectedSchools.isEmpty()) addRenderableWidget(confirmButton);
        } else {
            addRenderableWidget(confirmButton);
        }

        renderBookmarks();

        if (animateSchoolButtons) {
            nextButton.setAlpha(0.0f);
            backButton.setAlpha(0.0f);
            confirmButton.setAlpha(0.0f);
            anims.addSchoolControlButton(nextButton);
            anims.addSchoolControlButton(backButton);
            anims.addSchoolControlButton(confirmButton);
            anims.startSchoolListAnimation();
        }
    }

    private int getLearnedEligibleSchoolCount() {
        return (int) schoolEntries.stream().filter(this::isSchoolChoiceLearned).count();
    }

    private int getSchoolSelectionLimit() {
        int available = schoolEntries.size();
        int configuredLimit = Configuration.getMaxSchools();

        return switch (Configuration.getSchoolPriceType()) {
            case STANDARD -> configuredLimit == 0 ? available : Math.min(configuredLimit, available);
            case XP -> !Configuration.isSchoolXpMaxSchoolsLimitEnabled() || configuredLimit == 0 ? available : Math.min(configuredLimit, available);
            case POINTS -> available;
        };
    }

    private int getMaximumAffordableSchoolCount() {
        List<Integer> schoolCosts = schoolEntries.stream()
                .filter(school -> !isSchoolChoiceLearned(school))
                .map(school -> Configuration.getSchoolPointsCost(school.id()))
                .sorted()
                .toList();
        int remainingPoints = getRemainingStudyPoints() + points;
        int additionalAffordableSchools = 0;
        for (int cost : schoolCosts) {
            if (cost > remainingPoints) break;
            remainingPoints -= cost;
            additionalAffordableSchools++;
        }
        return getLearnedEligibleSchoolCount() + additionalAffordableSchools;
    }

    private int getRemainingSchoolSlots() {
        return Math.max(0, getUnselectedSchoolSlotCount() - selectedSchools.size());
    }

    private int getUnselectedSchoolSlotCount() {
        return Math.max(0, getSchoolSelectionLimit() - getLearnedEligibleSchoolCount());
    }

    private int getRemainingStudyPoints() {
        return Math.max(0, Configuration.getMaxPoints() - getSpentStudyPoints() - points);
    }

    private int getSpentStudyPoints() {
        return schoolEntries.stream()
                .filter(this::isSchoolChoiceLearned)
                .mapToInt(school -> Configuration.getSchoolPointsCost(school.id()))
                .sum();
    }

    private boolean canSelectSchool(ResourceLocation schoolId) {
        if (selectedSchools.contains(schoolId)) return true;
        if (isConfigPointsType()) {
            return Configuration.getSchoolPointsCost(schoolId) <= getRemainingStudyPoints();
        }
        if (isConfigXPType() && !Configuration.isSchoolXpBulkLearningAllowed()
                && !selectedSchools.isEmpty()) {
            return false;
        }
        return getRemainingSchoolSlots() > 0;
    }

    private boolean canCompletePointsSelection() {
        int remainingBudget = Math.max(0, Configuration.getMaxPoints() - getSpentStudyPoints());
        if (points == remainingBudget) return true;

        return schoolEntries.stream()
                .filter(school -> !isSchoolChoiceLearned(school))
                .filter(school -> !selectedSchools.contains(school.id()))
                .noneMatch(school -> Configuration.getSchoolPointsCost(school.id()) <= getRemainingStudyPoints());
    }

    private int xpCostSchools() {
        return Configuration.getSchoolXpCost(selectedSchools, getLearnedEligibleSchoolCount());
    }

    private boolean isSchoolChoiceLearned(SchoolEntry entry) {
        return groups.isChoiceLearned(entry.id(), learnedSchools);
    }

    private boolean isSchoolIdLearned(ResourceLocation schoolId) {
        if (learnedSchools.contains(schoolId)) return true;
        SchoolGroupManager.SchoolGroup group = groups.getGroupForSchool(schoolId);
        return group != null && groups.isChoiceLearned(group.id(), learnedSchools);
    }

    private int getCurrentPlayerTotalXP() {
        return Minecraft.getInstance().player == null
                ? total_player_xp
                : ExperienceUtils.getCurrentExperiencePoints(Minecraft.getInstance().player);
    }

    private ResourceLocation getSchoolIcon(ResourceLocation school) {
        if (school == null) {
            return ResourceLocation.fromNamespaceAndPath(Unraveling_spells.MODID, "textures/gui/icons/schools/null.png");
        }

        ResourceLocation schoolIcon = ResourceLocation.fromNamespaceAndPath(Unraveling_spells.MODID,
                String.format("textures/gui/icons/schools/%s_school.png", school.getPath().toLowerCase(Locale.ROOT)));
        if (Minecraft.getInstance().getResourceManager().getResource(schoolIcon).isPresent()) {
            return schoolIcon;
        }
        return ResourceLocation.fromNamespaceAndPath(Unraveling_spells.MODID, "textures/gui/icons/schools/null.png");
    }

    private void refreshSchoolTypesFromConfig() {
        schoolTypes.clear();
        schoolEntries.clear();
        schoolTypes.addAll(SchoolRegistry.REGISTRY.stream().toList());
        if (!Configuration.isEldritchSchoolLearningEnabled()) {
            schoolTypes.remove(SchoolRegistry.ELDRITCH.get());
        }
        schoolTypes.removeIf(school ->
                Configuration.isSchoolLearningDisabled(school.getId()));
        List<ResourceLocation> visibleIds = groups.getVisibleSchoolIds(
                schoolTypes.stream().map(SchoolType::getId).toList());
        for (ResourceLocation id : visibleIds) {
            SchoolGroupManager.SchoolGroup group = groups.getGroup(id);
            if (group != null) {
                schoolEntries.add(new SchoolEntry(id, null, group));
            } else {
                SchoolType school = SchoolRegistry.getSchool(id);
                if (school != null) schoolEntries.add(new SchoolEntry(id, school, null));
            }
        }
        int lastPageIndex = schoolEntries.isEmpty()
                ? 0
                : ((schoolEntries.size() - 1) / SCHOOLS_VISIBLE_COUNT) * SCHOOLS_VISIBLE_COUNT;
        currentIndex = Math.max(0, Math.min(currentIndex, lastPageIndex));
    }

    public void onSchoolGroupsUpdated() {
        ResourceLocation previousSchoolId = currentSchool == null ? null : currentSchool.id();
        refreshSchoolTypesFromConfig();
        currentSchool = previousSchoolId == null ? null : schoolEntries.stream()
                .filter(school -> school.id().equals(previousSchoolId))
                .findFirst()
                .orElse(null);

        if (activeLearningTab == LearningTab.SCHOOLS) {
            learningSchoolsTab();
        } else if (activeLearningTab == LearningTab.SPELLS) {
            learningSpellsTab();
        }
    }

    private void renderSchoolIcon(GuiGraphics guiGraphics, SchoolEntry school, int x, int y) {
        guiGraphics.blit(getSchoolIcon(school.id()),
                x, y,
                0, 0,
                32, 38,
                32, 38);
    }

    private String getSchoolName(SchoolType school, int maxChars) {
        return truncateSchoolName(school.getDisplayName().getString(), maxChars);
    }

    private String getSchoolName(SchoolEntry school, int maxChars) {
        Component name = school.isGroup()
                ? SchoolGroupManager.getNameComponent(groups.getName(school.id()))
                : school.displayName();
        return truncateSchoolName(name.getString(), maxChars);
    }

    private String truncateSchoolName(String name, int maxChars) {
        char[] chars = name.toCharArray();
        StringBuilder result = new StringBuilder();

        if (chars.length > maxChars) {
            for (int i = 0; i < maxChars; i++) {
                if (i == maxChars - 2 || i == maxChars - 1) {
                    result.append('.');
                    continue;
                }
                result.append(chars[i]);
            }
        } else {
            return name;
        }
        return result.toString();
    }

    //
    // SPELL TAB ********************************************************
    //

    void learningSpellsTab() {
        activeLearningTab = LearningTab.SPELLS;
        clearWidgets();
        particles.clearSchoolParticles();
        visibleSpellButtons.clear();
        previousSpellPageButton = null;
        nextSpellPageButton = null;
        previousSchoolSwitchButton = null;
        nextSchoolSwitchButton = null;
        learnSpellButton = null;

        List<SchoolEntry> learnedSchoolEntries = new ArrayList<>(schoolEntries.stream()
                .filter(this::isSchoolChoiceLearned)
                .toList());

        if (currentSchool != null && learnedSchoolEntries.stream()
                .noneMatch(school -> school.id().equals(currentSchool.id()))) {
            learnedSchoolEntries.add(currentSchool);
        }

        if (currentSchool == null) {
            currentSchool = learnedSchoolEntries.stream()
                    .findFirst()
                    .orElse(null);
            currentSpellPage = 0;
        }

        List<AbstractSpell> currentSchoolSpells = getCurrentSchoolSpells();
        if (currentSpell == null || !currentSchoolSpells.contains(currentSpell)) {
            currentSpell = currentSchoolSpells.stream().findFirst().orElse(null);
        }

        if (spellListTransition == SpellListTransition.NONE) {
            spellTabContentAlpha = 1.0f;
        }

        createSpellsButtons();

        int currentSchoolIndex = learnedSchoolEntries.indexOf(currentSchool);
        int schoolPanelX = left + 20;
        int schoolArrowY = (guiType.equals(ClientConfiguration.GUItype.CLASSIC)) ? centerY - 8 : top + 4;

        previousSchoolSwitchButton = new ArrowButton(
                (guiType.equals(ClientConfiguration.GUItype.CLASSIC)) ? schoolPanelX - 11 : centerX - 64 - 12,
                schoolArrowY, "left") {
            @Override
            public void onPress() {
                if (isActive()) {
                    anims.switchSchoolWithSpellListAnimation(learnedSchoolEntries.get(currentSchoolIndex - 1));
                }
            }

            @Override
            public boolean isActive() {
                return active && spellListTransition == SpellListTransition.NONE && currentSchoolIndex > 0;
            }
        };
        nextSchoolSwitchButton = new ArrowButton(
                (guiType.equals(ClientConfiguration.GUItype.CLASSIC)) ? schoolPanelX + 56 + 2 : centerX + 64 + 3,
                schoolArrowY, "right") {
            @Override
            public void onPress() {
                if (isActive()) {
                    anims.switchSchoolWithSpellListAnimation(learnedSchoolEntries.get(currentSchoolIndex + 1));
                }
            }

            @Override
            public boolean isActive() {
                return active && spellListTransition == SpellListTransition.NONE &&
                        currentSchoolIndex >= 0 && currentSchoolIndex + 1 < learnedSchoolEntries.size();
            }
        };

        //mini buttons
        int miniButtonX = getSpellPanelX() + 8;
        int firstMiniButtonY = getSpellPanelY() + 46;
        learnSpellButton = new HoldSpellLearnButton(miniButtonX, firstMiniButtonY) {
            @Override
            protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
                super.renderWidget(guiGraphics, mouseX, mouseY, ticks);
                if (mouseX >= getX() && mouseX < getX() + getWidth()
                        && mouseY >= getY() && mouseY < getY() + getHeight()) {
                    int cost = getCurrentSpellLearningCost();
                    Component costText = Component.translatable("ui.unraveling_spells.tooltip.learning_cost", cost);
                    Component conflictText = Component.translatable("ui.unraveling_spells.tooltip.learning_conflict").withStyle(ChatFormatting.RED);
                    Component learnedText = Component.translatable("ui.unraveling_spells.tooltip.learned").withStyle(ChatFormatting.GREEN);

                    if (learnedSpells.contains(currentSpell.getSpellResource())) {
                        hoveredNameTooltip = learnedText;
                        isSpellTooltipActive = false;
                    } else {
                        if (!SpellConflictManager.hasConflict(currentSpell.getSpellResource(), learnedSpells)) {
                            hoveredNameTooltip = costText;
                            isSpellTooltipActive = true;
                        } else {
                            hoveredNameTooltip = conflictText;
                            isSpellTooltipActive = false;
                        }
                    }

                } else isSpellTooltipActive = false;
            }

            @Override
            protected void onConfirmed() {
                learnCurrentSpell();
            }

            @Override
            public boolean isActive() {
                return active && canLearnCurrentSpell();
            }
        };
        MiniButtons descriptionSpellButton = new MiniButtons(miniButtonX, firstMiniButtonY + 14, MiniButtons.MiniType.DESCRIPTION) {
            @Override
            public void onPress() {
                setSpellInfoTab(SpellInfoTab.DESCRIPTION);
            }

            @Override
            public boolean isActive() {
                return active && currentSpell != null && activeSpellInfoTab != SpellInfoTab.DESCRIPTION;
            }
        };
        MiniButtons conflictsSpellButton = new MiniButtons(miniButtonX, firstMiniButtonY + 28, MiniButtons.MiniType.CONFLICTS) {
            @Override
            public void onPress() {
                setSpellInfoTab(SpellInfoTab.CONFLICTS);
            }

            @Override
            public boolean isActive() {
                return active && currentSpell != null && activeSpellInfoTab != SpellInfoTab.CONFLICTS;
            }
        };
        MiniButtons characteristicSpellButton = new MiniButtons(miniButtonX, firstMiniButtonY + 42, MiniButtons.MiniType.CHARACTERISTIC) {
            @Override
            public void onPress() {
                setSpellInfoTab(SpellInfoTab.CHARACTERISTICS);
            }

            @Override
            public boolean isActive() {
                return active && currentSpell != null && activeSpellInfoTab != SpellInfoTab.CHARACTERISTICS;
            }
        };

        addRenderableWidget(previousSchoolSwitchButton);
        addRenderableWidget(nextSchoolSwitchButton);
        addRenderableWidget(learnSpellButton);
        addRenderableWidget(descriptionSpellButton);
        addRenderableWidget(conflictsSpellButton);
        addRenderableWidget(characteristicSpellButton);

        renderBookmarks();
    }

    private void createSpellsButtons() {
        if (currentSchool == null) return;

        List<AbstractSpell> schoolSpells = getCurrentSchoolSpells();

        int totalPages = Math.max(1, (schoolSpells.size() + SPELLS_PER_PAGE - 1) / SPELLS_PER_PAGE);
        currentSpellPage = Math.max(0, Math.min(currentSpellPage, totalPages - 1));

        int firstSpellIndex = currentSpellPage * SPELLS_PER_PAGE;
        int rowWidth = SPELLS_PER_PAGE * SPELL_BUTTON_SIZE;
        int rowX = left + (panelWidth - rowWidth) / 2;
        int rowY = top + panelHeight - SPELL_BUTTON_SIZE - 7;
        boolean animateEntering = spellListTransition == SpellListTransition.ENTERING;

        for (int positionOnPage = 0; positionOnPage < SPELLS_PER_PAGE; positionOnPage++) {
            int spellIndex = firstSpellIndex + positionOnPage;
            AbstractSpell spell = spellIndex < schoolSpells.size()
                    ? schoolSpells.get(spellIndex)
                    : null;

            SpellButton spellButton = new SpellButton(
                    rowX + positionOnPage * SPELL_BUTTON_SIZE,
                    animateEntering ? rowY + SPELL_LIST_ANIMATION_OFFSET : rowY,
                    spell
            ) {
                @Override
                public void onPress() {
                    if (getSpell() != null) {
                        currentSpell = getSpell();
                    }
                }

                @Override
                public boolean isSelected() {
                    return getSpell() != null && currentSpell == getSpell();
                }

                @Override
                public boolean isBlocked() {
                    return getSpell() != null &&
                            SpellConflictManager.hasConflict(getSpell().getSpellResource(), learnedSpells);
                }

                @Override
                public boolean isLearned() {
                    return getSpell() != null
                            && SpellLearningHelper.isLearned(
                            getSpell(), getMinecraft().player);
                }
            };

            if (animateEntering) {
                spellButton.setAlpha(0.0f);
            }

            visibleSpellButtons.add(spellButton);
            addRenderableWidget(spellButton);

            if (animateEntering) {
                AnimationCompat.animate(this,
                        spellButton.getY(), rowY,
                        SPELL_LIST_ANIMATION_DURATION, AnimationCompat.Easing.EASE_OUT,
                        value -> spellButton.setY(Math.round(value)));
                AnimationCompat.animate(this,
                        0.0f, 1.0f,
                        SPELL_LIST_FADE_DURATION, AnimationCompat.Easing.LINEAR,
                        spellButton::setAlpha);
            }
        }

        createSpellPageButtons(rowX, rowY, rowWidth, totalPages, animateEntering);
    }

    private void createSpellPageButtons(int rowX, int rowY, int rowWidth, int totalPages, boolean animateFadeIn) {
        previousSpellPageButton = new ArrowButton(rowX - 11, rowY + 2, "left") {
            @Override
            public void onPress() {
                if (spellListTransition == SpellListTransition.NONE && isActive()) {
                    currentSpellPage--;
                    learningSpellsTab();
                }
            }

            @Override
            public boolean isActive() {
                return active && spellListTransition == SpellListTransition.NONE && currentSpellPage > 0;
            }
        };

        nextSpellPageButton = new ArrowButton(rowX + rowWidth + 2, rowY + 2, "right") {
            @Override
            public void onPress() {
                if (spellListTransition == SpellListTransition.NONE && isActive()) {
                    currentSpellPage++;
                    learningSpellsTab();
                }
            }

            @Override
            public boolean isActive() {
                return active && spellListTransition == SpellListTransition.NONE
                        && currentSpellPage + 1 < totalPages;
            }
        };

        if (animateFadeIn) {
            previousSpellPageButton.setAlpha(0.0f);
            nextSpellPageButton.setAlpha(0.0f);
        }

        addRenderableWidget(previousSpellPageButton);
        addRenderableWidget(nextSpellPageButton);

        if (animateFadeIn) {
            AnimationCompat.animate(this,
                    0.0f, 1.0f,
                    SPELL_ARROW_FADE_DURATION, AnimationCompat.Easing.EASE_OUT,
                    previousSpellPageButton::setAlpha);
            AnimationCompat.animate(this,
                    0.0f, 1.0f,
                    SPELL_ARROW_FADE_DURATION, AnimationCompat.Easing.EASE_OUT,
                    nextSpellPageButton::setAlpha);
        }
    }

    private List<AbstractSpell> getCurrentSchoolSpells() {
        if (currentSchool == null) return List.of();

        if (currentSchool.isGroup()) return groups.getSpells(currentSchool.id());

        return allSpells.stream()
                .filter(spell -> spell.getSchoolType() != null)
                .filter(spell -> currentSchool.id().equals(spell.getSchoolType().getId()))
                .toList();
    }

    private List<AbstractSpell> getSpellsForSchoolEntry(SchoolEntry entry) {
        if (entry == null) return List.of();
        if (entry.isGroup()) return groups.getSpells(entry.id());
        return allSpells.stream()
                .filter(spell -> spell.getSchoolType() != null)
                .filter(spell -> entry.id().equals(spell.getSchoolType().getId()))
                .toList();
    }

    //
    // PLAYER TAB ********************************************************
    //

    void playerInfoTab() {
        activeLearningTab = LearningTab.PLAYERINFO;
        clearWidgets();
        particles.clear();

        renderBookmarks();
    }

    //
    // ANIMATIONS *************************************************************
    //
    int getSchoolButtonX(int positionOnPage) {
        return Math.round(left + ((float) panelWidth / 2)
                - (SCHOOLBUTTON_STEP * ((float) SCHOOLS_VISIBLE_COUNT / 2)))
                + SCHOOLBUTTON_STEP * positionOnPage;
    }

    int getSpellPanelX() {
        return (guiType.equals(ClientConfiguration.GUItype.CLASSIC)) ? left + 91 : left + 17;
    }

    int getSpellPanelY() {
        return (guiType.equals(ClientConfiguration.GUItype.CLASSIC)) ? top + 16 : top + 21;
    }

    int getSchoolDetailsWindowX() {
        return (width - DETAILS_WINDOW_WIDTH) / 2; // SCHOOL_DETAILS_WINDOW_WIDTH = 240
    }

    int getSchoolDetailsWindowY() {
        return (height - DETAILS_WINDOW_HEIGHT) / 2; // SCHOOL_DETAILS_WINDOW_HEIGHT = 136
    }

    int getQuestionWindowX() {
        return (width - QUESTION_WINDOW_WIDTH) / 2;
    }

    int getQuestionWindowY() {
        return (height - QUESTION_WINDOW_HEIGHT) / 2;
    }

    //
    // TAB RENDER *************************************************************
    //

    private void renderSchoolsTab(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (isConfigPointsType()) {
            final int STEP = 2;
            int maxPoints = Configuration.getMaxPoints();
            int spentPoints = Math.min(maxPoints, getSpentStudyPoints() + points);
            int pointsY = top + panelHeight - 25;
            for (int i = 0; i < maxPoints; i++) {
                int x = Math.round(left + ((float) panelWidth / 2) - (maxPoints * 14 + (maxPoints - 1) * STEP) / 2.0f + i * (14 + STEP));
                int textureY = i < maxPoints - spentPoints ? 48 : 32;
                guiGraphics.blit(TEXTURE_BUTTONS, x, pointsY, 224, textureY, 14, 14);
            }
        }
    }

    private void renderSpellsTab(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, spellTabContentAlpha);

        //school panel
        int SCHOOL_PANEL_WEIGHT = 56;
        int SCHOOL_PANEL_HEIGHT = 86;
        int SCHOOL_PANEL_X = left + 20;
        int SCHOOL_PANEL_Y = centerY - (SCHOOL_PANEL_HEIGHT/2) + Math.round(schoolPanelYOffset);

        if (guiType.equals(ClientConfiguration.GUItype.CLASSIC)) {
            blitNineSliced(guiGraphics, TEXTURE_BUTTONS, SCHOOL_PANEL_X, SCHOOL_PANEL_Y,
                    SCHOOL_PANEL_WEIGHT, SCHOOL_PANEL_HEIGHT,
                    10, 10,
                    10, 10,
                    56, 32,
                    0, 48);

            renderSchoolIcon(guiGraphics, currentSchool,
                    SCHOOL_PANEL_X + (SCHOOL_PANEL_WEIGHT/2) - 16,
                    SCHOOL_PANEL_Y + 10);

            if (!isSchoolChoiceLearned(currentSchool)) {
                Component previewOnlyText = Component.translatable("ui.unraveling_spells.school.preview_only");
                int previewTextWidth = SCHOOL_PANEL_WEIGHT - 8;
                int previewTextX = SCHOOL_PANEL_X + 4;
                int previewTextY = SCHOOL_PANEL_Y + 65;
                int previewTextColor = ((int) (spellTabContentAlpha * 255f) << 24) | FONTDISABLED_COLOR;

                for (FormattedCharSequence line : font.split(previewOnlyText, previewTextWidth)) {
                    if (previewTextY + font.lineHeight > SCHOOL_PANEL_Y + SCHOOL_PANEL_HEIGHT - 1) { break; }

                    guiGraphics.drawString(font, line,
                            previewTextX + (previewTextWidth - font.width(line)) / 2,
                            previewTextY,
                            previewTextColor, false);
                    previewTextY += font.lineHeight;
                }
            }
        } else if (guiType.equals(ClientConfiguration.GUItype.LARGER)) {
            SCHOOL_PANEL_WEIGHT = 128;
            SCHOOL_PANEL_HEIGHT = 16;
            SCHOOL_PANEL_X = centerX - (SCHOOL_PANEL_WEIGHT / 2);
            SCHOOL_PANEL_Y = top + 4;

            blitNineSliced(guiGraphics, TEXTURE_BUTTONS,
                    SCHOOL_PANEL_X, SCHOOL_PANEL_Y,
                    SCHOOL_PANEL_WEIGHT, SCHOOL_PANEL_HEIGHT,
                    4, 4,
                    4, 4,
                    32, 16,
                    64, 0);
        }

        guiGraphics.drawCenteredString(font, getSchoolName(currentSchool, (guiType.equals(ClientConfiguration.GUItype.CLASSIC)) ? 9 : 16),
                SCHOOL_PANEL_X + (SCHOOL_PANEL_WEIGHT / 2),
                (guiType.equals(ClientConfiguration.GUItype.CLASSIC)) ?
                        SCHOOL_PANEL_Y + (SCHOOL_PANEL_HEIGHT/2) + 10 : SCHOOL_PANEL_Y + (SCHOOL_PANEL_HEIGHT/2) - 3,
                ((int) (spellTabContentAlpha * 255f) << 24) | FONT_COLOR);

        String fullSchoolName = currentSchool.displayName().getString();
        String displayedSchoolName = getSchoolName(currentSchool,
                guiType.equals(ClientConfiguration.GUItype.CLASSIC) ? 9 : 16);
        int schoolTitleX = SCHOOL_PANEL_X + (SCHOOL_PANEL_WEIGHT / 2);
        int schoolTitleY = (guiType.equals(ClientConfiguration.GUItype.CLASSIC))
                ? SCHOOL_PANEL_Y + (SCHOOL_PANEL_HEIGHT / 2) + 10
                : SCHOOL_PANEL_Y + (SCHOOL_PANEL_HEIGHT / 2) - 3;
        int schoolNameHalfWidth = font.width(displayedSchoolName) / 2;
        if (fullSchoolName.length() > displayedSchoolName.length()
                && mouseX >= schoolTitleX - schoolNameHalfWidth && mouseX <= schoolTitleX + schoolNameHalfWidth
                && mouseY >= schoolTitleY - 2 && mouseY <= schoolTitleY + font.lineHeight) {
            hoveredNameTooltip = currentSchool.displayName();
        }

        // spell panel
        final int SPELL_PANEL_X = getSpellPanelX();
        final int SPELL_PANEL_Y = getSpellPanelY();

        blitNineSliced(guiGraphics, TEXTURE_BUTTONS,
                SPELL_PANEL_X, SPELL_PANEL_Y,
                SPELL_PANEL_WIDTH, SPELL_PANEL_HEIGHT,
                10, 10,
                10, 10,
                56, 32,
                0, 48);

        // spell icon and spell title
        if(currentSpell != null) {
            guiGraphics.blit(currentSpell.getSpellIconResource(),
                    SPELL_PANEL_X+10, SPELL_PANEL_Y+10, 0, 0, 32, 32, 32, 32);

            if (SpellLearningHelper.isLearned(currentSpell, getMinecraft().player)) {
                guiGraphics.blit(TEXTURE_BUTTONS,
                        SPELL_PANEL_X+8, SPELL_PANEL_Y+8,
                        36, 220, 36, 36);
            } else if (SpellLearningHelper.hasAnyLearnedLevel(currentSpell, getMinecraft().player)) {
                guiGraphics.blit(TEXTURE_BUTTONS,
                        SPELL_PANEL_X+8, SPELL_PANEL_Y+8,
                        72, 220, 36, 36);
            } else {
                guiGraphics.blit(TEXTURE_BUTTONS,
                        SPELL_PANEL_X+8, SPELL_PANEL_Y+8,
                        0, 220, 36, 36);
            }

            if (!isSchoolChoiceLearned(currentSchool)) {
                Component previewOnlyText = Component.literal("\n").append(Component.translatable("ui.unraveling_spells.school.preview_only").withStyle(ChatFormatting.DARK_GRAY));
                renderWrappedSpellTitle(guiGraphics, currentSpell.getDisplayName(getMinecraft().player).setStyle(Style.EMPTY).append(previewOnlyText));
            } else {
                renderWrappedSpellTitle(guiGraphics, currentSpell.getDisplayName(getMinecraft().player).setStyle(Style.EMPTY));
            }

            final int scaleSize = 100;
            int maxLevel = currentSpell.getMaxLevel();
            int learnedLevel = getCurrentSpellLearnedLevel();
            int displayedProgress = Configuration.isStudyingByLevels() ? learnedLevel :
                    (SpellLearningHelper.isLearned(currentSpell, getMinecraft().player) ? maxLevel : 0);
            if (Configuration.isStudyingByLevels()) drawFillingScale(guiGraphics,
                    SPELL_PANEL_X + 40 + ((SPELL_PANEL_WIDTH-40) / 2) - (scaleSize/2), SPELL_PANEL_Y + 35, scaleSize, 2,
                    maxLevel, displayedProgress, maxLevel);

            refreshSpellTextArea();
            spellTextArea.render(guiGraphics, mouseX, mouseY);
        }

        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private void renderPlayerTab(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        blitNineSliced(guiGraphics, TEXTURE_BUTTONS, left + 15, (int) (centerY - (120 / 2)),
                70, 120,
                10, 10,
                10, 10,
                56, 32,
                0, 48);
        if (this.minecraft.player != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(guiGraphics,
                    left + 15, centerY - 60,
                    left + 85, centerY + 60,
                    30, -0.25f, mouseX, mouseY, this.minecraft.player);
            guiGraphics.drawCenteredString(font, this.minecraft.player.getDisplayName().getString(),
                    left + 50, centerY + 30, FONT_COLOR);
        }

        final int textX = left + 95;

        drawLine(guiGraphics, textX-5, top + 22, 190);

        guiGraphics.drawString(font,
                String.format(Component.translatable("ui.unraveling_spells.playertab.learned_spells").getString(), learnedSpells.size(), amountSpellsLearned()),
                textX, top+22+5, FONT_COLOR);
        drawFillingScale(guiGraphics, textX, top+44, 180, 2, amountSpellsLearned(), learnedSpells.size());

        drawLine(guiGraphics, textX-5, top + 54, 190);

        guiGraphics.drawString(font,
                String.format(Component.translatable("ui.unraveling_spells.playertab.learned_schools").getString(),
                        getLearnedEligibleSchoolCount(),
                        isConfigPointsType() ? getMaximumAffordableSchoolCount() : getSchoolSelectionLimit()),
                textX, top+54+5, FONT_COLOR);
        int schoolMaximum = isConfigPointsType() ? getMaximumAffordableSchoolCount() : getSchoolSelectionLimit();
        drawFillingScale(guiGraphics, textX, top+76, 180, 2, schoolMaximum, getLearnedEligibleSchoolCount());

        drawLine(guiGraphics, textX-5, top + 86, 190);
    }

    private void drawLine(GuiGraphics guiGraphics, int posX, int posY, int sizeX) {
        for (int i = 1; i <= sizeX/3; i++) {
            int contentAlpha = Math.round(((float) i / (sizeX/3f)) * 255f);
            guiGraphics.fill(posX+i-1, posY, posX+i, posY+1, (contentAlpha << 24) | 0x907b5e);
            guiGraphics.fill(posX+sizeX-i-1, posY, posX+sizeX-i, posY+1, (contentAlpha << 24) | 0x907b5e);
        }
        guiGraphics.fill(posX+sizeX/3, posY, posX+sizeX-sizeX/3, posY+1, 0xff907b5e);
    }

    private void drawFillingScale(GuiGraphics guiGraphics, int posX, int posY, int sizeX, int sizeY, int totalNum, int givenNum) {
        if (totalNum <= 0) {
            guiGraphics.fill(posX, posY, posX+sizeX, posY+sizeY, 0xFF3a2c37);
            return;
        }
        int percent = (int) ((double) givenNum / totalNum * 100);
        int sizeScale = (int) ((double)sizeX * percent / 100);

        if (percent >= 100) {
            guiGraphics.fill(posX, posY, posX+sizeX, posY+sizeY, 0xFF997a99);
            return;
        }
        guiGraphics.fill(posX, posY, posX+sizeScale, posY+sizeY, 0xFF997a99);
        guiGraphics.fill(posX+sizeScale, posY, posX+sizeScale+(sizeX-sizeScale), posY+sizeY, 0xFF3a2c37);
    }

    private void drawFillingScale(GuiGraphics guiGraphics, int posX, int posY, int sizeX, int sizeY, int totalNum, int givenNum, int cutCount) {
        if (totalNum <= 0) {
            guiGraphics.fill(posX, posY, posX+sizeX, posY+sizeY, 0xFF3a2c37);
            return;
        }
        int percent = (int) ((double) givenNum / totalNum * 100);
        int sizeScale = (int) ((double)sizeX * percent / 100);

        if (percent > 100) {
            guiGraphics.fill(posX, posY, posX+sizeX, posY+sizeY, 0xFF997a99);
        } else {
            guiGraphics.fill(posX, posY, posX+sizeScale, posY+sizeY, 0xFF997a99);
            guiGraphics.fill(posX+sizeScale, posY, posX+sizeScale+(sizeX-sizeScale), posY+sizeY, 0xFF3a2c37);
        }

        if (cutCount <= 1) return;
        int cutGap = sizeX / cutCount;
        int cutX = posX;
        for (int i = 0; i < cutCount - 1; i++) {
            cutX += cutGap;
            guiGraphics.fill(cutX, posY, cutX+2, posY+sizeY, 0x80150e18);
        }
    }

    private int amountSpellsLearned() {
        int result = 0;
        List<ResourceLocation> conflicts = new ArrayList<>();

        for (AbstractSpell spell : allSpells) {
            for (ResourceLocation school : learnedSchools) {
                if (spell.getSchoolType() == SchoolRegistry.getSchool(school) && spell.isEnabled()) {
                    result += 1;
                }
            }
        }
        //Unraveling_spells.LOGGER.info(conflicts.toString());
        return result;
    }

    private void renderWrappedSpellTitle(GuiGraphics guiGraphics, Component title) {
        int titleX = getSpellPanelX() + 50;
        int titleY = getSpellPanelY() + 11;
        int titleWidth = SPELL_PANEL_WIDTH - 58;
        int titleBottom = getSpellPanelY() + 43;
        int titleColor = ((int) (spellTabContentAlpha * 255f) << 24) | FONT_COLOR;

        for (FormattedCharSequence line : font.split(title, titleWidth)) {
            if (titleY + font.lineHeight > titleBottom) break;
            guiGraphics.drawString(font, line,
                    titleX + (titleWidth - font.width(line)) / 2,
                    titleY,
                    titleColor,
                    false);
            titleY += font.lineHeight + 1;
        }
    }

    private boolean canLearnCurrentSpell() {
        if (currentSpell == null || spellListTransition != SpellListTransition.NONE) return false;

        ResourceLocation spellId = currentSpell.getSpellResource();
        if (SpellLearningHelper.isSchoolLearningDisabled(currentSpell)) return false;
        boolean eldritch = SpellLearningHelper.isEldritchSpell(currentSpell);
        int learningCost = getCurrentSpellLearningCost();
        boolean hasLearningResource = eldritch ? Configuration.isEldritchSchoolLearningEnabled()
                && getMenu().getStoredEldritchManuscriptCount() >= learningCost : getMenu().getStoredScrollCount() >= learningCost;
        boolean canProgress = Configuration.isStudyingByLevels()
                ? getCurrentSpellLearnedLevel() < currentSpell.getMaxLevel()
                : !learnedSpells.contains(currentSpell.getSpellResource());
        return currentSpell.getSchoolType() != null
                && isSchoolIdLearned(currentSpell.getSchoolType().getId())
                && hasLearningResource
                && canProgress
                && !SpellLearnedManager.isSpellDefaultLearned(spellId)
                && !SpellConflictManager.hasConflict(spellId, learnedSpells);
    }

    private int getCurrentSpellLearnedLevel() {
        if (currentSpell == null || getMinecraft().player == null) return 0;
        return SpellLearningHelper.getSpellCurrentLevel(currentSpell, getMinecraft().player);
    }

    private void learnCurrentSpell() {
        if (!canLearnCurrentSpell()) return;

        ResourceLocation spellId = currentSpell.getSpellResource();
        boolean eldritch = SpellLearningHelper.isEldritchSpell(currentSpell);
        int learningCost = getCurrentSpellLearningCost();

        getMenu().tableSlotChange(spellId, eldritch, learningCost);
        particles.startSpellParticle(!Configuration.IS_STUDYING_BY_LVLS.get() ||
                SpellLearningHelper.getSpellCurrentLevel(currentSpell, getMinecraft().player) == currentSpell.getMaxLevel() - 1);
    }

    private int getCurrentSpellLearningCost() {
        return currentSpell == null
                ? Configuration.getDefaultSpellScrollCost()
                : Configuration.getSpellScrollCost(currentSpell.getSpellResource());
    }

    private void renderModTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY, Component tooltipName) {
        final int tooltipWidth = font.width(tooltipName) + 32;
        final int tooltipHeight = 19;
        int tooltipX = Math.max(4, Math.min(mouseX + 6, width - tooltipWidth - 4));
        int tooltipY = Math.max(4, Math.min(mouseY - 8, height - tooltipHeight - 4));

        guiGraphics.flush();
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, 0.0f, 500.0f);

        blitNineSliced(guiGraphics, TEXTURE_BUTTONS,
                tooltipX, tooltipY, tooltipWidth, tooltipHeight,
                7, 7, 7, 7,
                32, 20, 128, 224);

        guiGraphics.drawCenteredString(font, tooltipName, tooltipX + (tooltipWidth/2),
                tooltipY+((tooltipHeight - font.lineHeight) / 2), 0xFFFFFFFF);

        guiGraphics.flush();
        guiGraphics.pose().popPose();
    }

    private void renderModTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY, Component tooltipName,  ResourceLocation icon, int iconSize) {
        final int tooltipWidth = font.width(tooltipName) + 32 + iconSize;
        final int tooltipHeight = 23;
        int tooltipX = Math.max(4, Math.min(mouseX + 6, width - tooltipWidth - 4));
        int tooltipY = Math.max(4, Math.min(mouseY - 8, height - tooltipHeight - 4));

        guiGraphics.flush();
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, 0.0f, 500.0f);

        blitNineSliced(guiGraphics, TEXTURE_BUTTONS,
                tooltipX, tooltipY, tooltipWidth, tooltipHeight,
                7, 7, 7, 7,
                32, 20, 128, 224);

        AnimationCompat.blit(guiGraphics, icon, tooltipX + 7, tooltipY - (iconSize / 2) + (tooltipHeight / 2),
                iconSize, iconSize, AnimationCompat.AnimEffect.pendulum(5f, 1f, 0.2f));

        guiGraphics.drawCenteredString(font, tooltipName, tooltipX + (tooltipWidth/2) + (iconSize/2),
                tooltipY+((tooltipHeight - font.lineHeight) / 2), 0xFFFFFFFF);

        guiGraphics.flush();
        guiGraphics.pose().popPose();
    }

    private void renderSpellLearningFill(GuiGraphics guiGraphics) {
        if (activeLearningTab != LearningTab.SPELLS || currentSpell == null || learnSpellButton == null) return;

        float progress = learnSpellButton.getHoldProgress();
        if (progress <= 0.0f) return;

        guiGraphics.flush();
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, 0.0f, 300.0f);

        fillIconFromBottom(guiGraphics,
                getSpellPanelX() + 10,
                getSpellPanelY() + 10,
                32, 32, progress);

        for (SpellButton button : visibleSpellButtons) {
            if (button.getSpell() == currentSpell) {
                fillIconFromBottom(guiGraphics,
                        button.getX() + 2,
                        button.getY() + 2,
                        16, 16, progress);
                break;
            }
        }

        guiGraphics.flush();
        guiGraphics.pose().popPose();
    }

    private void fillIconFromBottom(GuiGraphics guiGraphics, int x, int y, int width, int height, float progress) {
        int fillHeight = Math.max(1, Math.round(height * Math.min(1.0f, progress)));
        int fillY = y + height - fillHeight;
        guiGraphics.fill(x, fillY, x + width, y + height, 0xA0FFFFFF);
    }

    private void setSpellInfoTab(SpellInfoTab tab) {
        if (tab == null || activeSpellInfoTab == tab) return;
        activeSpellInfoTab = tab;
        spellTextAreaSource = null;
        refreshSpellTextArea();
    }

    private void refreshSpellTextArea() {
        if (spellTextArea == null) return;

        spellTextArea.setBounds(getSpellInfoX(), getSpellInfoY(), getSpellInfoWidth(), getSpellInfoHeight());

        boolean showLevelChanges = activeSpellInfoTab == SpellInfoTab.CHARACTERISTICS && Screen.hasShiftDown();
        if (spellTextAreaSource == currentSpell
                && spellTextAreaTabSource == activeSpellInfoTab
                && spellTextAreaShiftSource == showLevelChanges) {
            return;
        }

        spellTextAreaSource = currentSpell;
        spellTextAreaTabSource = activeSpellInfoTab;
        spellTextAreaShiftSource = showLevelChanges;
        spellTextArea.setText(getCurrentSpellInfoText());
    }

    private Component getCurrentSpellInfoText() {
        if (currentSpell == null) return Component.empty();

        return switch (activeSpellInfoTab) {
            case DESCRIPTION -> getCurrentSpellDescription();
            case CHARACTERISTICS -> getCurrentSpellCharacteristics();
            case CONFLICTS -> getCurrentSpellConflicts();
        };
    }

    private Component getCurrentSpellDescription() {
        Component guide = Component.translatable(currentSpell.getComponentId() + ".guide");
        String template = Configuration.getUniqueSpellInfo(currentSpell.getSpellResource());
        if (template == null) {
            return guide;
        }

        MutableComponent description = Component.empty();
        int textStart = 0;
        int guideMarker;
        while ((guideMarker = template.indexOf("{guide}", textStart)) >= 0) {
            description.append(Component.literal(template.substring(textStart, guideMarker)));
            description.append(guide.copy());
            textStart = guideMarker + "{guide}".length();
        }
        description.append(Component.literal(template.substring(textStart)));
        return description;
    }

    private Component getCurrentSpellCharacteristics() {
        LocalPlayer player = getMinecraft().player;
        if (player == null) {
            return Component.empty();
        }

        int spellLevel = currentSpell.getLevelFor(currentSpell.getMinLevel(), player);
        int nextBaseLevel = Math.min(currentSpell.getMaxLevel(), currentSpell.getMinLevel() + 1);
        int nextSpellLevel = currentSpell.getLevelFor(nextBaseLevel, player);
        boolean showLevelChanges = Screen.hasShiftDown() && nextSpellLevel > spellLevel;
        List<MutableComponent> uniqueInfo = currentSpell.getUniqueInfo(spellLevel, player);
        List<MutableComponent> nextUniqueInfo = currentSpell.getUniqueInfo(nextSpellLevel, player);
        MutableComponent characteristics = Component.empty();

        for (MutableComponent info : uniqueInfo) {
            MutableComponent line = info.copy().withStyle(ChatFormatting.DARK_GREEN);
            if (showLevelChanges) {
                Double currentValue = getTooltipNumericValue(info);
                Double nextValue = getMatchingTooltipNumericValue(info, nextUniqueInfo);
                if (currentValue != null && nextValue != null) {
                    line.append(getLevelChangeComponent(nextValue - currentValue));
                }
            }
            appendCharacteristicLine(characteristics, line);
        }

        if (currentSpell.getCastType() != CastType.INSTANT) {
            MutableComponent castTime = TooltipsUtils.getCastTimeComponent(
                    currentSpell.getCastType(),
                    Utils.timeFromTicks(currentSpell.getEffectiveCastTime(spellLevel, player), 2)).withStyle(ChatFormatting.BLUE);
            if (showLevelChanges) {
                double currentCastTime = currentSpell.getEffectiveCastTime(spellLevel, player) / 20.0;
                double nextCastTime = currentSpell.getEffectiveCastTime(nextSpellLevel, player) / 20.0;
                castTime.append(getLevelChangeComponent(nextCastTime - currentCastTime));
            }
            appendCharacteristicLine(characteristics, castTime);
        }

        int manaCost = currentSpell.getManaCost(spellLevel);
        if (manaCost > 0) {
            MutableComponent mana = TooltipsUtils.getManaCostComponent(currentSpell.getCastType(), manaCost).withStyle(ChatFormatting.BLUE);
            if (showLevelChanges) mana.append(getLevelChangeComponent(currentSpell.getManaCost(nextSpellLevel) - manaCost));
            appendCharacteristicLine(characteristics, mana);
        }

        if (currentSpell.getSpellCooldown() > 0) {
            int cooldown = MagicManager.getEffectiveSpellCooldown(currentSpell, player, CastSource.SPELLBOOK);
            appendCharacteristicLine(characteristics,
                    Component.translatable(
                                    "tooltip.irons_spellbooks.cooldown_length_seconds",
                                    Utils.timeFromTicks(cooldown, 2))
                            .withStyle(ChatFormatting.BLUE));
        }

        appendCharacteristicLine(characteristics, Component.literal("\n").append(Component.translatable("ui.unraveling_spells.characteristics.shift").withStyle(ChatFormatting.DARK_GRAY)));

        return characteristics;
    }

    private void appendCharacteristicLine(MutableComponent characteristics, Component line) {
        if (!characteristics.getString().isEmpty()) {
            characteristics.append("\n");
        }
        characteristics.append(line);
    }

    private Double getMatchingTooltipNumericValue(MutableComponent currentInfo, List<MutableComponent> nextUniqueInfo) {
        if (!(currentInfo.getContents() instanceof TranslatableContents currentContents)) {
            return null;
        }

        for (MutableComponent nextInfo : nextUniqueInfo) {
            if (nextInfo.getContents() instanceof TranslatableContents nextContents
                    && currentContents.getKey().equals(nextContents.getKey())) {
                return getTooltipNumericValue(nextInfo);
            }
        }
        return null;
    }

    private Double getTooltipNumericValue(Component info) {
        if (!(info.getContents() instanceof TranslatableContents contents)
                || contents.getArgs().length == 0) {
            return null;
        }

        Object value = contents.getArgs()[0];
        if (value instanceof Number number) {
            return number.doubleValue();
        }

        try {
            return Double.parseDouble(value.toString().replace(',', '.'));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Component getLevelChangeComponent(double levelChange) {
        String formattedChange = (levelChange > 0.0001 ? "+" : "") + formatStat(levelChange);
        return Component.translatable("ui.unraveling_spells.spell.level_change", formattedChange);
    }

    private String formatStat(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.0001) {
            return Long.toString(Math.round(value));
        }
        return String.format(Locale.ROOT, "%.2f", value)
                .replaceAll("0+$", "")
                .replaceAll("\\.$", "");
    }

    private Component getCurrentSpellConflicts() {
        List<ResourceLocation> conflictIds = SpellConflictManager.getConflictSpells(currentSpell.getSpellResource());
        if (conflictIds.isEmpty()) {
            return Component.translatable("ui.unraveling_spells.spell.conflicts.none");
        }

        MutableComponent conflicts = Component.translatable("ui.unraveling_spells.spell.conflicts.has");
        for (int index = 0; index < conflictIds.size(); index++) {
            ResourceLocation conflictId = conflictIds.get(index);
            AbstractSpell spell = SpellRegistry.getSpell(conflictId);
            MutableComponent conflictName = spell == null
                    ? Component.literal(conflictId.toString())
                    : spell.getDisplayName(getMinecraft().player).copy().setStyle(Style.EMPTY);

            if (spell != null && spell.getSchoolType() != null) {
                conflictName.withStyle(style -> style
                        .withUnderlined(true)
                        .withClickEvent(new ClickEvent(
                                ClickEvent.Action.SUGGEST_COMMAND,
                                SPELL_CONFLICT_LINK_PREFIX + conflictId)));
            }
            conflicts.append(conflictName);

            if (index + 1 < conflictIds.size()) {
                conflicts.append(", ");
            }
        }
        return conflicts;
    }

    private boolean openClickedConflictSpell(double mouseX, double mouseY) {
        if (activeSpellInfoTab != SpellInfoTab.CONFLICTS || spellTextArea == null) {
            return false;
        }

        Style style = spellTextArea.getStyleAtPosition(mouseX, mouseY);
        ClickEvent clickEvent = style == null ? null : style.getClickEvent();
        if (clickEvent == null
                || clickEvent.getAction() != ClickEvent.Action.SUGGEST_COMMAND
                || !clickEvent.getValue().startsWith(SPELL_CONFLICT_LINK_PREFIX)) {
            return false;
        }

        ResourceLocation spellId = ResourceLocation.tryParse(
                clickEvent.getValue().substring(SPELL_CONFLICT_LINK_PREFIX.length()));
        AbstractSpell targetSpell = spellId == null ? null : SpellRegistry.getSpell(spellId);
        if (targetSpell == null || targetSpell.getSchoolType() == null) {
            return false;
        }
        if (SpellLearningHelper.isEldritchSpell(targetSpell)
                && !Configuration.isEldritchSchoolLearningEnabled()) {
            return false;
        }

        SchoolEntry targetSchool = schoolEntries.stream()
                .filter(entry -> entry.memberSchoolIds().contains(targetSpell.getSchoolType().getId()))
                .findFirst()
                .orElse(new SchoolEntry(targetSpell.getSchoolType().getId(), targetSpell.getSchoolType(), null));
        List<AbstractSpell> targetSchoolSpells = getSpellsForSchoolEntry(targetSchool);
        int targetIndex = targetSchoolSpells.indexOf(targetSpell);
        if (targetIndex < 0) return false;

        currentSchool = targetSchool;
        currentSpell = targetSpell;
        currentSpellPage = targetIndex / SPELLS_PER_PAGE;
        pendingSchool = null;
        spellListTransition = SpellListTransition.NONE;
        schoolPanelYOffset = 0.0f;
        spellTextAreaSource = null;
        learningSpellsTab();
        return true;
    }

    private boolean isSpellTextAreaAvailable() {
        return activeLearningTab == LearningTab.SPELLS
                && !isSyncing
                && currentSpell != null
                && spellTextArea != null;
    }

    private int getSpellInfoX() {
        return getSpellPanelX() + SPELL_INFO_X_OFFSET;
    }

    private int getSpellInfoY() {
        return getSpellPanelY() + SPELL_INFO_Y_OFFSET;
    }

    private int getSpellInfoWidth() {
        return SPELL_PANEL_WIDTH - SPELL_INFO_X_OFFSET - 8;
    }

    private int getSpellInfoHeight() {
        return SPELL_PANEL_HEIGHT - SPELL_INFO_Y_OFFSET - 8;
    }

    //
    // MODAL WINDOWS AND BOOKMARKS *******************************************************
    //

    private void renderBookmarks() {
        BookmarkButton scrollsBookmark = new BookmarkButton(left + 5, top + panelHeight - 1, BookmarkButton.BookmarkType.SCROLLS) {
            @Override
            public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
                super.renderWidget(guiGraphics, mouseX, mouseY, ticks);

                guiGraphics.blit(ResourceLocation.fromNamespaceAndPath(Unraveling_spells.MODID, "textures/item/spell_scroll.png"),
                        getX()+1, getY()+1,
                        0, 0,
                        16, 16,
                        16,16);

                if (isMouseOver(mouseX, mouseY)) {
                    String count = Integer.toString(getMenu().getStoredScrollCount());
                    guiGraphics.drawString(font, count,
                            getX() + (getWidth() - font.width(count)) / 2, getY()+18,
                            FONT_COLOR, false);
                }
            }

            @Override
            public boolean isActive() {
                return false;
            }
        };

        addRenderableWidget(scrollsBookmark);

        int nextBookmarkX = left + 25;
        if (Configuration.isEldritchSchoolLearningEnabled()) {
            BookmarkButton eldritchBookmark = new BookmarkButton(
                    nextBookmarkX, top + panelHeight - 1,
                    BookmarkButton.BookmarkType.SCROLLS) {
                @Override
                public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
                    super.renderWidget(guiGraphics, mouseX, mouseY, ticks);

                    guiGraphics.renderItem(
                            new ItemStack(ItemRegistry.ELDRITCH_PAGE.get()),
                            getX() + 1, getY() + 1);

                    if (isMouseOver(mouseX, mouseY)) {
                        String count = Integer.toString(getMenu().getStoredEldritchManuscriptCount());
                        guiGraphics.drawString(font, count,
                                getX() + (getWidth() - font.width(count)) / 2,
                                getY() + 18,
                                FONT_COLOR, false);
                    }
                }

                @Override
                public boolean isActive() {
                    return false;
                }
            };
            addRenderableWidget(eldritchBookmark);
            nextBookmarkX += 20;
        }

        BookmarkButton questionBookmark = new BookmarkButton(nextBookmarkX, top + panelHeight - 1, BookmarkButton.BookmarkType.QUESTION) {
            @Override
            public void onPress() {
                anims.openQuestionWindow();
            }
        };

        addRenderableWidget(questionBookmark);

        BookmarkButton schoolBookmark = new BookmarkButton(left-14, top+5, BookmarkButton.BookmarkType.BLUE) {
            @Override
            public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
                super.renderWidget(guiGraphics, mouseX, mouseY, ticks);
                if (isActive() && mouseX >= getX() + 1 && mouseX < getX() + getWidth() - 1
                        && mouseY >= getY() && mouseY < getY() + 16) {
                    hoveredNameTooltip = getTitle();
                }
            }

            @Override
            public void onPress() {
                learningSchoolsTab();
            }

            @Override
            public boolean isPressed() {
                return activeLearningTab.equals(LearningTab.SCHOOLS);
            }
        };
        BookmarkButton spellBookmark = new BookmarkButton(left-14, top+22, BookmarkButton.BookmarkType.YELLOW) {
            @Override
            public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
                super.renderWidget(guiGraphics, mouseX, mouseY, ticks);
                if (isActive() && mouseX >= getX() + 1 && mouseX < getX() + getWidth() - 1
                        && mouseY >= getY() && mouseY < getY() + 16) {
                    hoveredNameTooltip = getTitle();
                }
            }

            @Override
            public void onPress() {
                if (getLearnedEligibleSchoolCount() > 0) { learningSpellsTab(); }
            }

            @Override
            public boolean isPressed() {
                return activeLearningTab.equals(LearningTab.SPELLS);
            }

            @Override
            public boolean isActive() {
                return getLearnedEligibleSchoolCount() > 0;
            }
        };
        BookmarkButton playerBookmark = new BookmarkButton(left - 14, top + 39, BookmarkButton.BookmarkType.RED) {
            @Override
            public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
                super.renderWidget(guiGraphics, mouseX, mouseY, ticks);
                if (isActive() && mouseX >= getX() + 1 && mouseX < getX() + getWidth() - 1
                        && mouseY >= getY() && mouseY < getY() + 16) {
                    hoveredNameTooltip = getTitle();
                }
            }

            @Override
            public void onPress() {
                playerInfoTab();
            }

            @Override
            public boolean isPressed() {
                return activeLearningTab.equals(LearningTab.PLAYERINFO);
            }

            @Override
            public boolean isActive() {
                return getLearnedEligibleSchoolCount() > 0;
            }
        };

        BookmarkButton takeBookBookmark = new BookmarkButton(left - 14, top + panelHeight - 18, BookmarkButton.BookmarkType.GRAY) {
            @Override
            public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
                super.renderWidget(guiGraphics, mouseX, mouseY, ticks);
                if (isActive() && mouseX >= getX() + 1 && mouseX < getX() + getWidth() - 1
                        && mouseY >= getY() && mouseY < getY() + 16) {
                    hoveredNameTooltip = getTitle();
                }
            }

            @Override
            public void onPress() {
                if (getMinecraft().gameMode == null || menu.isBookMenu()) return;
                getMinecraft().gameMode.handleInventoryButtonClick(menu.containerId, MagicLecternMenu.BUTTON_TAKE_BOOK);
            }
        };

        addRenderableWidget(schoolBookmark);
        addRenderableWidget(spellBookmark);
        addRenderableWidget(playerBookmark);
        if (!menu.isBookMenu()) addRenderableWidget(takeBookBookmark);
    }

    // School details window
    private void renderSchoolDetailsWindow(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (schoolDetailed == null) {
            return;
        }

        float progress = Math.max(0.0f, Math.min(1.0f, schoolDetailsWindowProgress));
        float scale = 0.92f + 0.08f * progress;
        int contentAlpha = Math.round(progress * 255f);
        int windowX = getSchoolDetailsWindowX();
        int windowY = getSchoolDetailsWindowY();
        float windowCenterX = windowX + DETAILS_WINDOW_WIDTH / 2.0f;
        float windowCenterY = windowY + DETAILS_WINDOW_HEIGHT / 2.0f;
        List<AbstractSpell> schoolSpells = getSpellsForSchoolEntry(schoolDetailed);
        int visibleRows = getSchoolDetailsVisibleRows();
        int visibleSpellCount = visibleRows * 8;
        schoolDetailsScrollRows = Math.max(0, Math.min(schoolDetailsScrollRows,
                getSchoolDetailsMaxScrollRows(schoolDetailed)));
        AbstractSpell hoveredSpell = null;

        guiGraphics.flush();
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, 0.0f, 400.0f);
        guiGraphics.fill(0, 0, width, height, Math.round(progress * 0xB8) << 24);
        guiGraphics.pose().popPose();

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(windowCenterX, windowCenterY, 410.0f);
        guiGraphics.pose().scale(scale, scale, 1.0f);
        guiGraphics.pose().translate(-windowCenterX, -windowCenterY, 0.0f);
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, progress);

        // bg
        blitNineSliced(guiGraphics, TEXTURE_BUTTONS,
                windowX, windowY,
                DETAILS_WINDOW_WIDTH, DETAILS_WINDOW_HEIGHT,
                10, 10,
                10, 10,
                56, 32,
                0, 48);

        // school icon 'n bg
        blitNineSliced(guiGraphics, TEXTURE_BUTTONS, windowX + 10, (int) (windowCenterY - (86 / 2)),
                56, 86,
                10, 10,
                10, 10,
                56, 32,
                0, 48);

        renderSchoolIcon(guiGraphics, schoolDetailed,
                windowX + 10 + (56/2) - 16,
                (int) (windowCenterY - (86 / 2)) + 10);

        guiGraphics.drawCenteredString(font, getSchoolName(schoolDetailed, 9),
                windowX + 10 + (56 / 2),
                (int) (windowCenterY + 12),
                (contentAlpha << 24) | FONT_COLOR);

        drawLine(guiGraphics, windowX + 66 + 14, windowY + 20, 150);
        drawLine(guiGraphics, windowX + 66 + 14, windowY + DETAILS_WINDOW_HEIGHT - 20, 150);

        int gridY = windowY + 32;
        int viewportBottom = windowY + DETAILS_WINDOW_HEIGHT - 28;
        int firstVisibleSpell = schoolDetailsScrollRows * 8;
        int spellsToRender = Math.min(visibleSpellCount, Math.max(0, schoolSpells.size() - firstVisibleSpell));

        guiGraphics.enableScissor(windowX + 73, gridY, windowX + DETAILS_WINDOW_WIDTH - 10, viewportBottom);

        for (int visibleIndex = 0; visibleIndex < spellsToRender; visibleIndex++) {
            int index = visibleIndex + schoolDetailsScrollRows * 8;
            final int MAX_SPELLS_ROW = 8;
            int row = visibleIndex / MAX_SPELLS_ROW; // SPELLS PER ROW
            int positionInRow = index % MAX_SPELLS_ROW;
            int spellsBeforeRow = index - positionInRow;
            int spellsInRow = Math.min(MAX_SPELLS_ROW, schoolSpells.size() - spellsBeforeRow);
            int rowX = windowX + 62 + ((DETAILS_WINDOW_WIDTH - 66) - spellsInRow * 20) / 2;
            int spellX = rowX + positionInRow * 20;
            int spellY = gridY + row * 20;

            AbstractSpell spell = schoolSpells.get(index);
            boolean hovered = isScaledSchoolDetailsSpellHovered(
                    mouseX, mouseY,
                    spellX, spellY,
                    scale, windowCenterX, windowCenterY);

            guiGraphics.blit(spell.getSpellIconResource(),
                    spellX + 2, spellY + 2 - (hovered ? 1 : 0),
                    0, 0,
                    16, 16,
                    16, 16);
            if (hovered) {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        spellX, spellY - 1,
                        0, 176,
                        20,22);
                hoveredSpell = spell;
            } else {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        spellX, spellY,
                        0, 156,
                        20,20);
            }
        }
        guiGraphics.disableScissor();

        if (schoolSpells.size() > visibleSpellCount) {
            int trackX = windowX + DETAILS_WINDOW_WIDTH - 10;
            int trackY = gridY;
            int trackHeight = viewportBottom - gridY;
            guiGraphics.fill(trackX, trackY, trackX + 2, trackY + trackHeight, (contentAlpha << 24) | 0x554B53);
            int totalRows = (schoolSpells.size() + 7) / 8;
            int thumbHeight = Math.max(10, trackHeight * visibleRows / totalRows);
            int maxScroll = Math.max(1, totalRows - visibleRows);
            int thumbY = trackY + (trackHeight - thumbHeight) * schoolDetailsScrollRows / maxScroll;
            guiGraphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, (contentAlpha << 24) | FONT_COLOR);
        }

        if (schoolSpells.isEmpty()) {
            guiGraphics.drawCenteredString(font,
                    Component.translatable("ui.unraveling_spells.no_spells"),
                    windowX + DETAILS_WINDOW_WIDTH / 2 + 66,
                    windowY + DETAILS_WINDOW_HEIGHT / 2,
                    (contentAlpha << 24) | FONTDISABLED_COLOR);
        }

        int closeColor = isSchoolDetailsCloseButtonHovered(mouseX, mouseY)
                ? 0xFFFFFF
                : FONTDISABLED_COLOR;
        guiGraphics.drawCenteredString(font, "×",
                windowX + DETAILS_WINDOW_WIDTH - 12,
                windowY + 9,
                (contentAlpha << 24) | closeColor);

        guiGraphics.flush();
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        guiGraphics.pose().popPose();

        if (hoveredSpell != null && progress >= 0.99f && !schoolDetailsWindowClosing) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0f, 0.0f, 1000.0f);
            guiGraphics.renderTooltip(font, getSchoolDetailsSpellTooltip(hoveredSpell), mouseX, mouseY);
            guiGraphics.flush();
            guiGraphics.pose().popPose();
        } else if (progress >= 0.99f && !schoolDetailsWindowClosing
                && isScaledSchoolDetailsTitleHovered(mouseX, mouseY, scale, windowCenterX, windowCenterY)
                && schoolDetailed.displayName().getString().length() > getSchoolName(schoolDetailed, 9).length()) {
            guiGraphics.renderTooltip(font, schoolDetailed.displayName(), mouseX, mouseY);
        }
    }

    private int getSchoolDetailsVisibleRows() {
        return Math.max(1, (DETAILS_WINDOW_HEIGHT - 20 - 34) / 20);
    }

    private int getSchoolDetailsVisibleSpellCount() {
        return getSchoolDetailsVisibleRows() * 8;
    }

    private int getSchoolDetailsMaxScrollRows(SchoolEntry entry) {
        if (entry == null) return 0;
        int totalRows = (getSpellsForSchoolEntry(entry).size() + 7) / 8;
        return Math.max(0, totalRows - getSchoolDetailsVisibleRows());
    }

    private boolean isInsideSchoolDetailsSpellViewport(double mouseX, double mouseY) {
        int windowX = getSchoolDetailsWindowX();
        int windowY = getSchoolDetailsWindowY();
        return mouseX >= windowX + 76 && mouseX < windowX + DETAILS_WINDOW_WIDTH - 10
                && mouseY >= windowY + 34 && mouseY < windowY + DETAILS_WINDOW_HEIGHT - 20;
    }

    private float getSchoolDetailsScale() {
        float progress = Math.max(0.0f, Math.min(1.0f, schoolDetailsWindowProgress));
        return 0.92f + 0.08f * progress;
    }

    private double toSchoolDetailsLogicalY(double screenY) {
        float windowCenterY = getSchoolDetailsWindowY() + DETAILS_WINDOW_HEIGHT / 2.0f;
        return windowCenterY + (screenY - windowCenterY) / getSchoolDetailsScale();
    }

    private double toSchoolDetailsLogicalX(double screenX) {
        float windowCenterX = getSchoolDetailsWindowX() + DETAILS_WINDOW_WIDTH / 2.0f;
        return windowCenterX + (screenX - windowCenterX) / getSchoolDetailsScale();
    }

    private int getSchoolDetailsScrollbarTrackY() {
        return getSchoolDetailsWindowY() + 34;
    }

    private int getSchoolDetailsScrollbarTrackHeight() {
        return getSchoolDetailsWindowY() + DETAILS_WINDOW_HEIGHT - 20 - getSchoolDetailsScrollbarTrackY();
    }

    private int getSchoolDetailsScrollbarThumbHeight() {
        int totalRows = getSpellsForSchoolEntry(schoolDetailed).size() / 8
                + (getSpellsForSchoolEntry(schoolDetailed).size() % 8 == 0 ? 0 : 1);
        int trackHeight = getSchoolDetailsScrollbarTrackHeight();
        return Math.max(10, trackHeight * getSchoolDetailsVisibleRows() / Math.max(1, totalRows));
    }

    private boolean isInsideSchoolDetailsScrollbar(double mouseX, double mouseY) {
        double logicalX = toSchoolDetailsLogicalX(mouseX);
        double logicalY = toSchoolDetailsLogicalY(mouseY);
        int trackX = getSchoolDetailsWindowX() + DETAILS_WINDOW_WIDTH - 8;
        int trackY = getSchoolDetailsScrollbarTrackY();
        int trackHeight = getSchoolDetailsScrollbarTrackHeight();
        return logicalX >= trackX - 5 && logicalX <= trackX + 7
                && logicalY >= trackY && logicalY < trackY + trackHeight;
    }

    private void updateSchoolDetailsScrollFromMouse(double mouseY) {
        int maxScroll = getSchoolDetailsMaxScrollRows(schoolDetailed);
        int trackY = getSchoolDetailsScrollbarTrackY();
        int trackHeight = getSchoolDetailsScrollbarTrackHeight();
        int thumbHeight = getSchoolDetailsScrollbarThumbHeight();
        double logicalY = toSchoolDetailsLogicalY(mouseY);
        double scrollRange = Math.max(1, trackHeight - thumbHeight);
        double progress = (logicalY - trackY - thumbHeight / 2.0) / scrollRange;
        schoolDetailsScrollRows = Math.max(0, Math.min(maxScroll,
                (int) Math.round(progress * maxScroll)));
    }

    private boolean isScaledSchoolDetailsTitleHovered(double mouseX, double mouseY, float scale, float centerX, float centerY) {
        int windowX = getSchoolDetailsWindowX() + 10;
        int windowY = getSchoolDetailsWindowY() + (DETAILS_WINDOW_HEIGHT - 86) / 2 + 56;
        float renderedX = centerX + (windowX - centerX) * scale;
        float renderedY = centerY + (windowY - centerY) * scale;
        float renderedWidth = 56 * scale;
        return mouseX >= renderedX && mouseX <= renderedX + renderedWidth
                && mouseY >= renderedY && mouseY <= renderedY + 16 * scale;
    }

    private List<FormattedCharSequence> getSchoolDetailsSpellTooltip(AbstractSpell spell) {
        LocalPlayer player = getMinecraft().player;
        if (player == null) {
            return List.of(Component.translatable(spell.getComponentId()).getVisualOrderText());
        }

        int spellLevel = spell.getLevelFor(spell.getMinLevel(), player);
        List<FormattedCharSequence> tooltip = new ArrayList<>();
        tooltip.add(Component.translatable(spell.getComponentId())
                .withStyle(style -> style.withUnderlined(true))
                .getVisualOrderText());

        for (MutableComponent uniqueInfo : spell.getUniqueInfo(spellLevel, player)) {
            tooltip.add(uniqueInfo.copy()
                    .withStyle(ChatFormatting.DARK_GREEN)
                    .getVisualOrderText());
        }

        if (spell.getCastType() != CastType.INSTANT) {
            tooltip.add(TooltipsUtils.getCastTimeComponent(
                            spell.getCastType(),
                            Utils.timeFromTicks(
                                    spell.getEffectiveCastTime(spellLevel, player),
                                    2))
                    .withStyle(ChatFormatting.BLUE)
                    .getVisualOrderText());
        }

        int manaCost = spell.getManaCost(spellLevel);
        if (manaCost > 0) {
            tooltip.add(TooltipsUtils.getManaCostComponent(spell.getCastType(), manaCost)
                    .withStyle(ChatFormatting.BLUE)
                    .getVisualOrderText());
        }

        if (spell.getSpellCooldown() > 0) {
            int cooldown = MagicManager.getEffectiveSpellCooldown(
                    spell, player, CastSource.SPELLBOOK);
            tooltip.add(Component.translatable(
                            "tooltip.irons_spellbooks.cooldown_length_seconds",
                            Utils.timeFromTicks(cooldown, 2))
                    .withStyle(ChatFormatting.BLUE)
                    .getVisualOrderText());
        }

        tooltip.add(Component.empty().getVisualOrderText());
        tooltip.addAll(font.split(
                Component.translatable(spell.getComponentId() + ".guide")
                        .withStyle(ChatFormatting.GRAY),
                180));

        return tooltip;
    }

    private boolean isInsideSchoolDetailsWindow(double mouseX, double mouseY) {
        int windowX = getSchoolDetailsWindowX();
        int windowY = getSchoolDetailsWindowY();
        return mouseX >= windowX && mouseX < windowX + DETAILS_WINDOW_WIDTH
                && mouseY >= windowY && mouseY < windowY + DETAILS_WINDOW_HEIGHT;
    }

    private boolean isSchoolDetailsCloseButtonHovered(double mouseX, double mouseY) {
        int closeX = getSchoolDetailsWindowX() + DETAILS_WINDOW_WIDTH - 19;
        int closeY = getSchoolDetailsWindowY() + 5;
        return mouseX >= closeX && mouseX < closeX + 14
                && mouseY >= closeY && mouseY < closeY + 14;
    }

    private boolean isScaledSchoolDetailsSpellHovered(double mouseX, double mouseY, int spellX, int spellY, float scale, float centerX, float centerY) {
        float renderedX = centerX + (spellX - centerX) * scale;
        float renderedY = centerY + (spellY - centerY) * scale;
        float renderedSize = SPELL_BUTTON_SIZE * scale;
        return mouseX >= renderedX && mouseX < renderedX + renderedSize
                && mouseY >= renderedY && mouseY < renderedY + renderedSize;
    }

    private void renderQuestionWindow(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        float progress = Math.max(0.0f, Math.min(1.0f, questionWindowProgress));
        float scale = 0.92f + 0.08f * progress;
        int contentAlpha = Math.round(progress * 255.0f);
        int windowX = getQuestionWindowX();
        int windowY = getQuestionWindowY();
        float windowCenterX = windowX + QUESTION_WINDOW_WIDTH / 2.0f;
        float windowCenterY = windowY + QUESTION_WINDOW_HEIGHT / 2.0f;

        // animated school titles are submitted to the font buffer glyph by glyph
        // finish the underlying tab before drawing the modal layer over it
        guiGraphics.flush();
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, 0.0f, 400.0f);
        guiGraphics.fill(0, 0, width, height,
                Math.round(progress * 0xB8) << 24);
        guiGraphics.pose().popPose();

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(windowCenterX, windowCenterY, 410.0f);
        guiGraphics.pose().scale(scale, scale, 1.0f);
        guiGraphics.pose().translate(-windowCenterX, -windowCenterY, 0.0f);
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, progress);
        blitNineSliced(guiGraphics, TEXTURE_BUTTONS,
                windowX, windowY,
                QUESTION_WINDOW_WIDTH, QUESTION_WINDOW_HEIGHT,
                10, 10,
                10, 10,
                56, 32,
                0, 48);

        Component title = Component.translatable("ui.unraveling_spells.question.title");
        guiGraphics.drawCenteredString(font, title,
                windowX + QUESTION_WINDOW_WIDTH / 2,
                windowY + 12,
                (contentAlpha << 24) | FONT_COLOR);

        if (questionTextArea != null) {
            questionTextArea.setBounds(
                    windowX + 12,
                    windowY + 32,
                    QUESTION_WINDOW_WIDTH - 24,
                    QUESTION_WINDOW_HEIGHT - 42);
            questionTextArea.setTextColor((contentAlpha << 24) | FONT_COLOR);
            questionTextArea.render(guiGraphics, mouseX, mouseY);
        }

        int closeColor = isQuestionCloseButtonHovered(mouseX, mouseY)
                ? 0xFFFFFF
                : FONTDISABLED_COLOR;
        guiGraphics.drawCenteredString(font, "×",
                windowX + QUESTION_WINDOW_WIDTH - 12,
                windowY + 9,
                (contentAlpha << 24) | closeColor);

        guiGraphics.flush();
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        guiGraphics.pose().popPose();
    }

    private boolean isInsideQuestionWindow(double mouseX, double mouseY) {
        int windowX = getQuestionWindowX();
        int windowY = getQuestionWindowY();
        return mouseX >= windowX && mouseX < windowX + QUESTION_WINDOW_WIDTH
                && mouseY >= windowY && mouseY < windowY + QUESTION_WINDOW_HEIGHT;
    }

    private boolean isQuestionCloseButtonHovered(double mouseX, double mouseY) {
        int closeX = getQuestionWindowX() + QUESTION_WINDOW_WIDTH - 19;
        int closeY = getQuestionWindowY() + 5;
        return mouseX >= closeX && mouseX < closeX + 14
                && mouseY >= closeY && mouseY < closeY + 14;
    }

    //
    // SYNC ********************************************************
    //
    private void startSync() {
        if (isSyncing) return;

        //Unraveling_spells.LOGGER.info("Sync Started");

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (isInitialized) {
            updateUIFromSyncedData();
            return;
        }

        isSyncing = true;
        isSyncingCommonConfig = true;
        isSyncingSchools = true;
        isSyncingSpells = true;
        syncedSchoolIds.clear();
        syncedSpellIds.clear();
        ModMessages.sendToServer(new RequestSyncPacket());
    }

    private synchronized void updateUI(PlayerSchool schoolData, PlayerSpell spellData) {
        syncedSchoolIds.clear();
        syncedSchoolIds.addAll(schoolData.getSchools());
        syncedSpellIds.clear();
        syncedSpellIds.addAll(spellData.getSpells());
        updateUIFromSyncedData();
    }

    private synchronized void updateUIFromSyncedData() {
        refreshSchoolTypesFromConfig();

        learnedSchools.clear();
        learnedSchools.addAll(syncedSchoolIds);
        learnedSchools.removeIf(Configuration::isSchoolLearningDisabled);
        selectedSchools.clear();
        points = 0;

        learnedSpells.clear();
        learnedSpells.addAll(syncedSpellIds);

        if (getLearnedEligibleSchoolCount() == 0) {
            learningSchoolsTab();
        } else {
            learningSpellsTab();
        }
    }

    public void SyncSchools() {
        isSyncingSchools = false;
    }

    public void SyncCommonConfig() {
        isSyncingCommonConfig = false;
    }

    public void SyncSchools(List<ResourceLocation> schools) {
        syncedSchoolIds.clear();
        syncedSchoolIds.addAll(schools);
        SyncSchools();
    }

    public void SyncSpells() {
        isSyncingSpells = false;
    }

    public void SyncSpells(List<ResourceLocation> spells) {
        syncedSpellIds.clear();
        syncedSpellIds.addAll(spells);
        SyncSpells();
    }

    public void onSyncComplete() {
        if (isSyncingCommonConfig || isSyncingSchools || isSyncingSpells) {
            return;
        }

        isSyncing = false;
        isInitialized = true;

        //Unraveling_spells.LOGGER.info("Sync Completed");

        updateUIFromSyncedData();
    }
}
