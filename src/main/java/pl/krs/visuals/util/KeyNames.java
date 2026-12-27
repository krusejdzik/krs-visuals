package pl.krs.visuals.util;

import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/** Display names of GLFW keys in both languages. */
public final class KeyNames {
    private KeyNames() {}

    public static String name(int key) {
        if (key < 0) return Lang.t("Brak", "None");
        if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) return "Num " + (key - GLFW.GLFW_KEY_KP_0);
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
        String special = switch (key) {
            case GLFW.GLFW_KEY_LEFT_SHIFT -> Lang.t("Lewy Shift", "Left Shift");
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> Lang.t("Prawy Shift", "Right Shift");
            case GLFW.GLFW_KEY_LEFT_CONTROL -> Lang.t("Lewy Ctrl", "Left Ctrl");
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> Lang.t("Prawy Ctrl", "Right Ctrl");
            case GLFW.GLFW_KEY_LEFT_ALT -> Lang.t("Lewy Alt", "Left Alt");
            case GLFW.GLFW_KEY_RIGHT_ALT -> Lang.t("Prawy Alt", "Right Alt");
            case GLFW.GLFW_KEY_LEFT_SUPER -> Lang.t("Lewy Win", "Left Win");
            case GLFW.GLFW_KEY_RIGHT_SUPER -> Lang.t("Prawy Win", "Right Win");
            case GLFW.GLFW_KEY_MENU -> "Menu";
            case GLFW.GLFW_KEY_TAB -> "Tab";
            case GLFW.GLFW_KEY_CAPS_LOCK -> "Caps Lock";
            case GLFW.GLFW_KEY_SPACE -> Lang.t("Spacja", "Space");
            case GLFW.GLFW_KEY_ENTER -> "Enter";
            case GLFW.GLFW_KEY_BACKSPACE -> "Backspace";
            case GLFW.GLFW_KEY_ESCAPE -> "Esc";
            case GLFW.GLFW_KEY_INSERT -> "Insert";
            case GLFW.GLFW_KEY_DELETE -> "Delete";
            case GLFW.GLFW_KEY_HOME -> "Home";
            case GLFW.GLFW_KEY_END -> "End";
            case GLFW.GLFW_KEY_PAGE_UP -> "Page Up";
            case GLFW.GLFW_KEY_PAGE_DOWN -> "Page Down";
            case GLFW.GLFW_KEY_UP -> Lang.t("Strzałka w górę", "Up arrow");
            case GLFW.GLFW_KEY_DOWN -> Lang.t("Strzałka w dół", "Down arrow");
            case GLFW.GLFW_KEY_LEFT -> Lang.t("Strzałka w lewo", "Left arrow");
            case GLFW.GLFW_KEY_RIGHT -> Lang.t("Strzałka w prawo", "Right arrow");
            case GLFW.GLFW_KEY_PRINT_SCREEN -> "Print Screen";
            case GLFW.GLFW_KEY_SCROLL_LOCK -> "Scroll Lock";
            case GLFW.GLFW_KEY_PAUSE -> "Pause";
            case GLFW.GLFW_KEY_NUM_LOCK -> "Num Lock";
            case GLFW.GLFW_KEY_KP_DECIMAL -> "Num ,";
            case GLFW.GLFW_KEY_KP_DIVIDE -> "Num /";
            case GLFW.GLFW_KEY_KP_MULTIPLY -> "Num *";
            case GLFW.GLFW_KEY_KP_SUBTRACT -> "Num -";
            case GLFW.GLFW_KEY_KP_ADD -> "Num +";
            case GLFW.GLFW_KEY_KP_ENTER -> "Num Enter";
            case GLFW.GLFW_KEY_KP_EQUAL -> "Num =";
            default -> null;
        };
        if (special != null) return special;
        String n = GLFW.glfwGetKeyName(key, 0);
        if (n != null && !n.isEmpty()) return n.toUpperCase(Locale.ROOT);
        return Lang.t("Klawisz ", "Key ") + key;
    }
}
