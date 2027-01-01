package pl.krs.visuals.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.util.math.MatrixStack;

import java.util.ArrayList;

/** Each queued draw needs a distinct snapshot until its own command queue is cleared. */
public final class CommandMatrices {
    static final int LIMIT = 512;
    private final ArrayList<MatrixStack.Entry> saved = new ArrayList<>();
    private int used;

    public MatrixStack.Entry copy(MatrixStack.Entry pose, Operation<MatrixStack.Entry> create) {
        if (used == LIMIT) return create.call(pose);
        if (used == saved.size()) {
            MatrixStack.Entry fresh = create.call(pose);
            saved.add(fresh);
            used++;
            return fresh;
        }
        MatrixStack.Entry next = saved.get(used++);
        next.copy(pose); // copies position, normals and the normalization flag
        return next;
    }

    public void clear() { used = 0; }
}
