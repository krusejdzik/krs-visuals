package pl.krs.visuals.render;

/** A figure of the game that can bend its elbows and knees, see {@link Joints}. */
public interface Bendy {
    /** Null until something bends. */
    Joints krs$joints(boolean make);
}
