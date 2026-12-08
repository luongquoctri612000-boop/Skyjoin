package com.skyjoin.addon.modules;

import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.settings.StringSetting;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.ParentElement;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.MouseInput;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AutoSkyblock extends Module {
    private enum State { LOGIN, WAIT, MENU, DONE }

    private final SettingGroup sg = settings.getDefaultGroup();

    private final Setting<String> password = sg.add(new StringSetting.Builder()
        .name("password")
        .description("Mật khẩu nhập vào màn hình đăng nhập.")
        .defaultValue("612000")
        .build());

    private final Setting<Integer> delay = sg.add(new IntSetting.Builder()
        .name("delay-seconds")
        .description("Số giây đợi sau khi bấm Đăng nhập.")
        .defaultValue(5)
        .range(1, 30)
        .sliderRange(1, 15)
        .build());

    private final Setting<String> targetName = sg.add(new StringSetting.Builder()
        .name("server-name")
        .description("Tên vật phẩm trong menu cần bấm.")
        .defaultValue("skyblockfree")
        .build());

    private final Setting<Boolean> openMenu = sg.add(new BoolSetting.Builder()
        .name("open-menu")
        .description("Tự dùng vật phẩm hotbar để mở menu.")
        .defaultValue(true)
        .build());

    private final Setting<Integer> hotbarSlot = sg.add(new IntSetting.Builder()
        .name("hotbar-slot")
        .description("Ô hotbar (1-9) chứa vật phẩm mở menu.")
        .defaultValue(1)
        .range(1, 9)
        .sliderRange(1, 9)
        .visible(openMenu::get)
        .build());

    private final Setting<Integer> fallbackSlot = sg.add(new IntSetting.Builder()
        .name("fallback-slot")
        .description("Ô dự phòng của menu (-1 = tắt).")
        .defaultValue(13)
        .range(-1, 53)
        .sliderRange(-1, 26)
        .build());

    private State state = State.LOGIN;
    private int timer;
    private int menuWaited;
    private int openCooldown;
    private int openTries;
    private int findTicks;
    private int loginAttempts;
    private long ignoreResetUntil;

    public AutoSkyblock() {
        super(Categories.Misc, "auto-skyblock", "Tự đăng nhập rồi vào cụm SkyblockFree.");
    }

    @Override
    public void onActivate() {
        reset();
    }

    private void reset() {
        state = State.LOGIN;
        timer = 0;
        menuWaited = 0;
        openCooldown = 0;
        openTries = 0;
        findTicks = 0;
        loginAttempts = 0;
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        if (System.currentTimeMillis() < ignoreResetUntil) return;
        reset();
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        switch (state) {
            case LOGIN -> tickLogin();
            case WAIT -> {
                if (--timer <= 0) {
                    state = State.MENU;
                    menuWaited = 0;
                }
            }
            case MENU -> tickMenu();
            case DONE -> { }
        }
    }

    private void tickLogin() {
        Screen screen = mc.currentScreen;
        if (screen == null || screen instanceof HandledScreen) return;

        List<Element> all = new ArrayList<>();
        collect(screen, all);

        TextFieldWidget field = null;
        ClickableWidget loginButton = null;
        for (Element e : all) {
            if (field == null && e instanceof TextFieldWidget f) field = f;
            if (loginButton == null && e instanceof ButtonWidget b && isLoginText(b.getMessage().getString())) {
                loginButton = b;
            }
        }
        if (field == null || loginButton == null) return;

        if (loginAttempts >= 3) {
            warning("Đã thử đăng nhập 3 lần mà vẫn hiện màn hình đăng nhập, dừng lại (kiểm tra mật khẩu).");
            state = State.DONE;
            return;
        }
        loginAttempts++;

        field.setText(password.get());
        pressButton(screen, loginButton);
        info("Đã nhập mật khẩu và bấm Đăng nhập, đợi %d giây...", delay.get());

        state = State.WAIT;
        timer = delay.get() * 20;
    }

    private static boolean isLoginText(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        return t.contains("đăng nhập") || t.contains("dang nhap") || t.contains("login") || t.contains("log in");
    }

    private static void collect(Element element, List<Element> out) {
        out.add(element);
        if (element instanceof ParentElement parent) {
            for (Element child : parent.children()) collect(child, out);
        }
    }

    private static void pressButton(Screen screen, ClickableWidget widget) {
        double x = widget.getX() + widget.getWidth() / 2.0;
        double y = widget.getY() + widget.getHeight() / 2.0;
        Click click = new Click(x, y, new MouseInput(GLFW.GLFW_MOUSE_BUTTON_LEFT, 0));
        screen.mouseClicked(click, false);
        screen.mouseReleased(click);
    }

    private void tickMenu() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            if (++menuWaited > 20 * 40) giveUp("Chờ vào thế giới quá lâu.");
            return;
        }

        if (mc.currentScreen instanceof HandledScreen<?> screen) {
            clickTarget(screen);
            return;
        }
        if (mc.currentScreen != null) return;

        if (++menuWaited > 20 * 40) {
            giveUp("Không mở được menu chọn cụm.");
            return;
        }
        if (!openMenu.get()) return;

        if (openCooldown-- > 0) return;
        openCooldown = 20;

        if (++openTries > 8) {
            giveUp("Thử mở menu 8 lần không được, kiểm tra lại hotbar-slot.");
            return;
        }

        int slot = hotbarSlot.get() - 1;
        ItemStack stack = mc.player.getInventory().getStack(slot);
        if (stack.isEmpty()) return;

        InvUtils.swap(slot, false);
        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
    }

    private void clickTarget(HandledScreen<?> screen) {
        ScreenHandler handler = screen.getScreenHandler();
        String wanted = targetName.get().toLowerCase(Locale.ROOT);

        Slot target = null;
        for (Slot slot : handler.slots) {
            if (slot.inventory == mc.player.getInventory()) continue;
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) continue;
            if (stack.getName().getString().toLowerCase(Locale.ROOT).contains(wanted)) {
                target = slot;
                break;
            }
        }

        if (target == null) {
            if (++findTicks < 60) return;
            int fb = fallbackSlot.get();
            if (fb < 0 || fb >= handler.slots.size()) {
                giveUp("Không thấy vật phẩm '" + targetName.get() + "' trong menu.");
                return;
            }
            target = handler.slots.get(fb);
        }

        mc.interactionManager.clickSlot(handler.syncId, target.id, 0, SlotActionType.PICKUP, mc.player);
        info("Đã bấm vào %s.", targetName.get());

        state = State.DONE;
        ignoreResetUntil = System.currentTimeMillis() + 20_000;
    }

    private void giveUp(String reason) {
        warning(reason);
        state = State.DONE;
    }
        }
