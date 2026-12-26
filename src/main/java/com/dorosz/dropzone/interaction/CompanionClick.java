package com.dorosz.dropzone.interaction;

public final class CompanionClick {
    public enum Action {
        OPEN_WINDOW,
        TALK,
        GIVE,
        NOTHING
    }

    private CompanionClick() {
    }

    public static Action byTheOwner(InteractionStyle style, boolean sneaking, boolean handEmpty, boolean companionAcceptsTheItem) {
        if (style == InteractionStyle.RIGHT_CLICK_OPENS) {
            if (sneaking) {
                return Action.TALK;
            }
            return companionAcceptsTheItem ? Action.GIVE : Action.OPEN_WINDOW;
        }
        if (sneaking) {
            return handEmpty ? Action.OPEN_WINDOW : Action.NOTHING;
        }
        return companionAcceptsTheItem ? Action.GIVE : Action.TALK;
    }

    public static boolean picksTheHomeSpot(InteractionStyle style, boolean sneaking) {
        return sneaking || style == InteractionStyle.RIGHT_CLICK_OPENS;
    }

    public static boolean opensAWorkSite(InteractionStyle style, boolean sneaking, boolean withTheMainHand, boolean handEmpty) {
        if (style == InteractionStyle.RIGHT_CLICK_OPENS) {
            return !sneaking && withTheMainHand;
        }
        return handEmpty;
    }
}
