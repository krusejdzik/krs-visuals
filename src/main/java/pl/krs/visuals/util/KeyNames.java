package pl.krs.visuals.util;

import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/** Polish display names of GLFW keys. */
public final class KeyNames {
    private KeyNames() {}

    public static String name(int key) {
        if (key < 0) return "Brak";
        if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) return "Num " + (key - GLFW.GLFW_KEY_KP_0);
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
        String special = switch (key) {
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "Lewy Shift";
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "Prawy Shift";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "Lewy Ctrl";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "Prawy Ctrl";
            case GLFW.GLFW_KEY_LEFT_ALT -> "Lewy Alt";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "Prawy Alt";
            case GLFW.GLFW_KEY_LEFT_SUPER -> "Lewy Win";
            case GLFW.GLFW_KEY_RIGHT_SUPER -> "Prawy Win";
            case GLFW.GLFW_KEY_MENU -> "Menu";
            case GLFW.GLFW_KEY_TAB -> "Tab";
            case GLFW.GLFW_KEY_CAPS_LOCK -> "Caps Lock";
            case GLFW.GLFW_KEY_SPACE -> "Spacja";
            case GLFW.GLFW_KEY_ENTER -> "Enter";
            case GLFW.GLFW_KEY_BACKSPACE -> "Backspace";
            case GLFW.GLFW_KEY_ESCAPE -> "Esc";
            case GLFW.GLFW_KEY_INSERT -> "Insert";
            case GLFW.GLFW_KEY_DELETE -> "Delete";
            case GLFW.GLFW_KEY_HOME -> "Home";
            case GLFW.GLFW_KEY_END -> "End";
            case GLFW.GLFW_KEY_PAGE_UP -> "Page Up";
            case GLFW.GLFW_KEY_PAGE_DOWN -> "Page Down";
            case GLFW.GLFW_KEY_UP -> "Strzałka w górę";
            case GLFW.GLFW_KEY_DOWN -> "Strzałka w dół";
            case GLFW.GLFW_KEY_LEFT -> "Strzałka w lewo";
            case GLFW.GLFW_KEY_RIGHT -> "Strzałka w prawo";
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
        return "Klawisz " + key;
    }
}
