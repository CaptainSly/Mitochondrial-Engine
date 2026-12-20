package com.duckcraftian.upf.pe.item;

import static com.duckcraftian.upf.pe.ParasiteEve.AYA_STATS;
import static com.duckcraftian.upf.system.DataTypeHelper.*;

public class PEInventory {

    public static int[] slots = new int[60];
    public static int[] activeItems = slots;

    public static int slotCount, bonusSlotCount;
    public static byte[] equipment = new byte[128 * 0x20];
    public static byte[] special = new byte[9 * 0x20];

    public static int slotLimit, recAt;
    private static int trackedArmor;
    private static int trackedWeapon;

    public static void newGameInventory() {
        int capacity = u8(AYA_STATS.levelStats, 7);
        if (capacity > 50) capacity = 50;
        setAyaSlotCount(capacity);
        selectAya();

        for (int i = 49; i >= 0; i--) slots[i] = 0;
        addItem(0x44);
        addItem(0x96);
        addItem(0x3F);
        addItem(1);
        addItem(6);
        trackedWeapon = 0;
        trackedArmor = 1;
    }

    public static int getAyaSlotLimit() {
        if (slotCount + bonusSlotCount >= 0x33) return 0x32;
        return slotCount + bonusSlotCount;
    }

    public static void setAyaSlotCount(int count) {
        if (count >= 0x33) count = 0x32;
        slotCount = count;
        if (activeItems == slots) slotLimit = getAyaSlotLimit();
    }

    public static void selectAya() {
        activeItems = slots;
        slotLimit = getAyaSlotLimit();
    }

    public static int baseRecordAt(int index) {
        if (index < 0 || index >= 255) return -1;
        return AYA_STATS.ITEM_TABLE_OFFSET + index * 0x20;
    }

    public static byte[] lookupRecord(int value) {
        if (value >= 0x100 && value < 0x180) {
            recAt = (value - 0x100) * 0x20;
            return equipment;
        }

        if (value >= 1 && value <= 0xFF) {
            recAt = baseRecordAt(value - 1);
            return AYA_STATS.dataPack;
        }

        if (value >= 0x200 && value < 0x209) {
            recAt = (value - 0x200) * 0x20;
            return special;
        }

        return null;
    }

    public static int findFreeEquipmentRecord() {
        for (int i = 0; i < 128; i++)
            if (equipment[i * 0x20] == 0) return i;

        return -1;
    }

    public static int findFreeActiveSlot() {
        for (int i = 0; i < slotLimit; i++)
            if (activeItems[i] == 0) return i;

        return -1;
    }

    public static int findActiveSlot(int value) {
        for (int i = 0; i < slotLimit; i++)
            if (activeItems[i] == value) return i;

        return -1;
    }

    public static boolean findSlotByIndex(int id) {
        int record = findFreeEquipmentRecord();
        int slot = findFreeActiveSlot();
        if (record < 0 || slot < 0) return false;
        int base = baseRecordAt(id - 1);
        System.arraycopy(AYA_STATS.dataPack, base, equipment, record * 0x20, 0x20);
        selectAya();
        activeItems[slot] = record + 256;
        return true;
    }

    public static void clampAmmo(byte[] rec, int at) {
        int current = u16LE(rec, at + 0x0A);
        int cap = u8(rec, at + 0x09) + s16LE(rec, at + 0x12);
        if (cap >= 1000) cap = 999;
        if (cap < current) put16LE(rec, at + 0x0A, cap);
    }

    public static int writeSlotById(byte[] rec, int at) {
        int kind = u8(rec, at + 6);
        int failed = 0;
        int category;
        if (kind < 16) {
            if (kind != 0 && kind < 8) {
                if (kind - 4 > 0) category = kind - 5;
                else category = 0;
            } else {
                if (kind >= 19) category = kind - 19;
                else category = -1;
            }
        } else {
            category = kind - 16;
        }

        if (category >= 0 && category < 3) {
            if (findActiveSlot(category + 512) < 0) {
                int slot = findFreeActiveSlot();
                if (slot >= 0) activeItems[slot] = category + 512;
                else failed = 1;
            }

            int pool = category * 0x20;
            put16LE(special, pool + 0x0A, u16LE(special, pool + 0x0A) + u16LE(rec, at + 0x0A));
            clampAmmo(special, pool);
        } else failed = 1;

        return failed;
    }

    public static int addItem(int id) {
        int ret = 0;
        int slot = findFreeActiveSlot();
        if (id < 0x100) {
            int at = baseRecordAt(id - 1);
            if (at < 0) return ret;
            int kind = u8(AYA_STATS.dataPack, at + 6);
            if (kind >= 1 && kind <= 9) {
                if (findSlotByIndex(id)) ret = 0;
                else ret = 1;
            } else if (kind == 10 || (kind >= 12 && kind <= 15)) {
                if (slot >= 0) activeItems[slot] = id;
                else ret = 1;
            } else if (kind >= 16 && kind <= 18) {
                ret = writeSlotById(AYA_STATS.dataPack, at);
            }
        } else {
            if (slot >= 0) activeItems[slot] = id;
            else ret = 1;
        }

        return ret;
    }

    public static void initItemGrid() {
        for (int i = 0; i < 50; i++) slots[i] = 0;

        int i = 0;
        int kindOf = 0;

        do {
            int at = baseRecordAt(i);
            i += 1;
            if (at < 0) break;
            kindOf = u8(AYA_STATS.dataPack, at + 6);
        } while (kindOf != 0x13);

        int categoryBase = i;
        for (int cell = 0; cell < 9; cell++) {
            int src = baseRecordAt(categoryBase + cell % 3 - 1);
            System.arraycopy(AYA_STATS.dataPack, src, special, cell * 0x20, 0x20);
            special[cell * 0x20 + 0x09] = 0;
            put16LE(special, cell * 0x20 + 0x12, 999);
        }

        selectAya();
    }

}