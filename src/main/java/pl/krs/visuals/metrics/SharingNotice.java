package pl.krs.visuals.metrics;

/** Compiled into a reviewed release. No launch parameter, preset, resource pack or server flag can enable it. */
record SharingNotice(String controller, String contact, String detailsPl, String detailsEn) {
    // Must stay closed until the operator, hosting, recipients and applicable rights have been verified.
    static final SharingNotice LOCAL = new SharingNotice("", "", "", "");
    static final SharingNotice CURRENT = LOCAL;

    boolean available() {
        return !controller.isBlank() && !contact.isBlank() && !detailsPl.isBlank() && !detailsEn.isBlank();
    }
}
