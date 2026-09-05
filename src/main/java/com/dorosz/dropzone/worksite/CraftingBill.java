package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public record CraftingBill(ResourceLocation item, Mode mode, int count) {
    public enum Mode {
        TIMES,
        UNTIL_HAVE
    }

    public static final int MIN_COUNT = 1;
    public static final int MAX_COUNT = 999;
    public static final int MAX_BILLS = 12;
    private static final String FIELD_SEPARATOR = "|";
    private static final String BILL_SEPARATOR = ";";

    public CraftingBill {
        count = Mth.clamp(count, MIN_COUNT, MAX_COUNT);
    }

    public CraftingBill withMode(Mode newMode) {
        return new CraftingBill(this.item, newMode, this.count);
    }

    public CraftingBill withCount(int newCount) {
        return new CraftingBill(this.item, this.mode, newCount);
    }

    public String encode() {
        return this.item + FIELD_SEPARATOR + this.mode.name() + FIELD_SEPARATOR + this.count;
    }

    public static Optional<CraftingBill> decode(String raw) {
        String[] parts = raw.split("\\" + FIELD_SEPARATOR, -1);
        if (parts.length != 3) {
            return Optional.empty();
        }
        ResourceLocation item = ResourceLocation.tryParse(parts[0]);
        if (item == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new CraftingBill(item, Mode.valueOf(parts[1]), Integer.parseInt(parts[2])));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    public static String encodeList(List<CraftingBill> bills) {
        StringBuilder builder = new StringBuilder();
        for (CraftingBill bill : bills) {
            if (builder.length() > 0) {
                builder.append(BILL_SEPARATOR);
            }
            builder.append(bill.encode());
        }
        return builder.toString();
    }

    public static List<CraftingBill> decodeList(String raw) {
        List<CraftingBill> bills = new ArrayList<>();
        if (raw.isEmpty()) {
            return bills;
        }
        for (String entry : raw.split(BILL_SEPARATOR)) {
            if (bills.size() >= MAX_BILLS) {
                break;
            }
            decode(entry).ifPresent(bills::add);
        }
        return bills;
    }
}
