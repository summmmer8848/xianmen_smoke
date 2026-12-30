package cn.xianmen.core;

import java.text.Normalizer;

public final class Household {
    public enum Step { NAME, TILL, SOW, GROW, STORE, COMPLETE }
    private String name = "";
    private Step step = Step.NAME;
    public String name() { return name; }
    public Step step() { return step; }

    public boolean accept(String input) {
        if (step != Step.NAME) return false;
        if (!rename(input)) return false;
        step = Step.TILL;
        return true;
    }

    boolean rename(String input) {
        String value = Normalizer.normalize(input, Normalizer.Form.NFC).strip();
        if (value.isEmpty() || value.codePointCount(0,value.length()) > 12 ||
            !value.codePoints().allMatch(c -> Character.isLetterOrDigit(c) || "· ".indexOf(c)>=0) ||
            value.codePoints().noneMatch(Character::isLetterOrDigit)) return false;
        name = value;
        return true;
    }

    public boolean advance(Step expected) {
        if (expected != step || expected == Step.NAME || expected == Step.COMPLETE) return false;
        step = Step.values()[step.ordinal()+1];
        return true;
    }

    static Household restore(String name, String step) {
        Household h = new Household();
        h.name = name;
        h.step = Step.valueOf(step);
        return h;
    }
}
