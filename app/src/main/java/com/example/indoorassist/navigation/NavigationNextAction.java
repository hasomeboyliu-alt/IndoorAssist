package com.example.indoorassist.navigation;

/** Android-free decision for the shared manual "下一步" entry points. */
public final class NavigationNextAction {
    public enum Result { ADVANCE_SEGMENT, SHOW_ARRIVED, RETURN_HOME }

    private NavigationNextAction() { }

    public static Result resolve(boolean isArrived, int instructionIndex, int instructionCount) {
        if (isArrived) return Result.RETURN_HOME;
        if (instructionCount <= 0 || instructionIndex >= instructionCount - 1) return Result.SHOW_ARRIVED;
        return Result.ADVANCE_SEGMENT;
    }
}
