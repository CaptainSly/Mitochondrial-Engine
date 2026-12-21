package com.duckcraftian.upf.pe.disc;

import com.duckcraftian.upf.UPF;
import com.duckcraftian.upf.pe.ParasiteEve;
import com.duckcraftian.upf.pe.disc.problems.EntryProblem;
import com.duckcraftian.upf.pe.disc.problems.SetupProblem;
import com.duckcraftian.upf.pe.exceptions.SetupFailure;
import com.duckcraftian.upf.pe.rooms.RoomRange;
import com.duckcraftian.upf.ps1.data_types.PSXImage;
import com.duckcraftian.upf.ps1.disc.DiscEntry;
import com.duckcraftian.upf.ps1.disc.DiscFileSystem;
import com.duckcraftian.upf.ps1.disc.RawDiscEntry;
import com.duckcraftian.upf.ps1.disc.exceptions.NotRawImageException;
import com.duckcraftian.upf.serialization.UPDHSerializer;
import com.duckcraftian.upf.system.FileUtils;
import com.duckcraftian.upf.utils.ProgressListener;
import org.tinylog.Logger;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

import static com.duckcraftian.upf.pe.ParasiteEve.*;
import static com.duckcraftian.upf.pe.disc.SquareImageParser.*;
import static com.duckcraftian.upf.pe.disc.problems.EntryProblem.EntryProblemKind.*;
import static com.duckcraftian.upf.pe.disc.problems.SetupProblem.SetupProblemKind.*;
import static com.duckcraftian.upf.ps1.disc.DiscConstants.DATA_2048;
import static com.duckcraftian.upf.ps1.disc.DiscConstants.RAW_2352;
import static com.duckcraftian.upf.system.DataTypeHelper.u16LE;
import static com.duckcraftian.upf.system.DataTypeHelper.u32LE;

public class PERipper {

    public enum DiscId {
        DISC_1, DISC_2
    }

    public DiscId identify(DiscFileSystem fs) throws IOException {
        if (fs.findFile(DISC_1_PROGRAM) != null) return DiscId.DISC_1;
        if (fs.findFile(DISC_2_PROGRAM) != null) return DiscId.DISC_2;

        return null;
    }

    public List<EntryProblem> verify(DiscFileSystem fs, DiscTable table, ProgressListener progress) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        int fileCount = table.rows().length;
        List<EntryProblem> problems = new ArrayList<>();
        for (int i = 0; i < fileCount; i++) {
            digest.reset();

            RawDiscEntry row = table.rows()[i];
            progress.onProgress(i + 1, fileCount, row.path());

            DiscEntry entry = fs.findFile(row.path());
            if (entry == null) {
                problems.add(new EntryProblem(row.path(), MISSING));
                continue;
            }

            if (entry.lba() != row.lba() || entry.size() != row.iso_size()) {
                problems.add(new EntryProblem(row.path(), WRONG_LAYOUT));
                continue;
            }

            String actual = switch (row.mode()) {
                case DATA_2048 -> fs.hashFile(entry, digest);
                case RAW_2352 -> fs.hashRaw(entry, digest);
                default -> throw new IllegalArgumentException("Unknown mode '" + row.mode() + "' for " + row.path());
            };

            if (!actual.equals(row.sha1()))
                problems.add(new EntryProblem(row.path(), BAD_HASH));

        }

        return problems;
    }

    public DiscTable loadBundledTable(DiscId discId) throws URISyntaxException, IOException {
        String manifest = switch (discId) {
            case DISC_1 -> "d1_manifest.json";
            case DISC_2 -> "d2_manifest.json";
        };

        String manifestContent = FileUtils.readString(manifest);
        RawDiscEntry[] rows = UPF.GSON.fromJson(manifestContent, RawDiscEntry[].class);

        String exeName = switch (discId) {
            case DISC_1 -> DISC_1_PROGRAM;
            case DISC_2 -> DISC_2_PROGRAM;
        };

        return new DiscTable(discId, exeName, rows);
    }

    public void setup(ProgressListener progress) throws IOException, URISyntaxException, NoSuchAlgorithmException {
        Path dataDir = UPF.getEngineFolder("data");
        List<SetupProblem> problems = setupDisc(progress, dataDir);

        if (!problems.isEmpty())
            throw new SetupFailure(problems);
    }

    public void setup(Path dataDir, ProgressListener progress) throws IOException, NoSuchAlgorithmException, URISyntaxException {
        List<SetupProblem> problems = setupDisc(progress, dataDir);

        if (!problems.isEmpty())
            throw new SetupFailure(problems);
    }

    private List<SetupProblem> setupDisc(ProgressListener progress, Path dataDir) throws IOException, NoSuchAlgorithmException, URISyntaxException {
        List<SetupProblem> problems = new ArrayList<>();
        for (DiscId discId : DiscId.values()) {
            String discName = switch (discId) {
                case DISC_1 -> "pe_disc_1";
                case DISC_2 -> "pe_disc_2";
            };

            File disc = dataDir.resolve(discName + ".bin").toFile();
            if (!disc.exists()) {
                problems.add(new SetupProblem(discId.name(), FILE_NOT_FOUND, Optional.empty()));
                continue;
            }

            DiscFileSystem fs = null;
            try {

                try {
                    fs = new DiscFileSystem(dataDir.resolve(discName));
                } catch (NotRawImageException e) {
                    problems.add(new SetupProblem(discId.name(), NOT_RAW_IMAGE, Optional.empty()));
                    continue;
                }

                if (identify(fs) != discId) {
                    problems.add(new SetupProblem(discId.name(), WRONG_DISC, Optional.empty()));
                    continue;
                }

                List<EntryProblem> entryProblems = verify(fs, loadBundledTable(discId), progress);
                if (!entryProblems.isEmpty())
                    problems.add(new SetupProblem(discId.name(), BAD_ENTRIES, Optional.of(entryProblems)));

            } finally {
                if (fs != null)
                    fs.onDispose();
            }
        }

        return problems;
    }

    public List<RoomRange> readRoomTable(DiscFileSystem fs) throws IOException {
        byte[] slussyBacca = fs.readFile(fs.findFile(DISC_1_PROGRAM));
        long loadAddress = u32LE(slussyBacca, 0x18);

        List<RoomRange> ranges = new ArrayList<>();

        long tableFile = (DISC_1_PROG_TBL_RAM - loadAddress) + 0x800;
        for (int i = 0; i < ParasiteEve.ROOM_COUNT; i++) {
            long start = u32LE(slussyBacca, (int) (tableFile + i * 8));
            long packed = u32LE(slussyBacca, (int) (tableFile + i * 8 + 4));
            long scratchSectors = packed & 0xFF;
            long textureSectors = (packed >> 8) & 0xFFF;
            long roomSectors = (packed >> 20) & 0xFFF;

            ranges.add(new RoomRange(start, scratchSectors, textureSectors, roomSectors));
        }

        return ranges;
    }

    public void ripMovies(DiscFileSystem fs1, DiscFileSystem fs2, LinkedHashMap<String, byte[]> entries) throws IOException {
        DiscEntry pe = fs1.findFile("PE.IMG");
        String[] dirPath = {"FMV1", "FMV2", "XASTREAM"};
        List<String> movieNames = new ArrayList<>();
        for (String dir : dirPath) {
            DiscFileSystem fs;
            if (dir.equals("FMV1")) fs = fs1;
            else fs = fs2;

            DiscEntry directory = fs.findFile(dir);
            for (DiscEntry file : fs.listDir(directory.lba(), directory.size())) {
                String name = file.name().substring(0, file.name().indexOf("."));
                if (!name.contains("PEDISC0")) {
                    entries.put("movies/" + name, fs.readRawFile(file));
                    if (name.startsWith("FMV")) movieNames.add(name);

                    Logger.debug("Added: movies/" + name + " size=" + file.size());
                }
            }

            int[] b = readResidentBoundaries(fs1);
            byte[] blob = fs1.readSectors(pe, b[70], b[71] - b[70]);
            entries.put("movies/table", Arrays.copyOfRange(blob, 269840, 269840 + 47 * 20));
        }

        entries.put("movies/names", String.join("\n", movieNames).getBytes(StandardCharsets.UTF_8));
    }

    public void ripImages(DiscFileSystem fs1, DiscFileSystem fs2, Path outFile) throws IOException {
        List<RoomRange> ranges = readRoomTable(fs1);
        DiscEntry pe = fs1.findFile("PE.IMG");
        LinkedHashMap<String, byte[]> entries = new LinkedHashMap<>();

        for (int i = 0; i < ranges.size(); i++) {
            RoomRange range = ranges.get(i);
            if (range.scratch() == 0 && range.texture() == 0 && range.room() == 0)
                continue;

            int map = i + 1;
            String mapName = "m";
            if (map <= 9)
                mapName = "m00" + map;
            else if (map >= 10 && map < 100)
                mapName = "m0" + map;
            else if (map >= 100)
                mapName = "m" + map;

            byte[] scratch = fs1.readSectors(pe, range.start(), (int) range.scratch());
            byte[] texture = fs1.readSectors(pe, range.start() + range.scratch(), (int) range.texture());
            byte[] room = fs1.readSectors(pe, range.start() + range.scratch() + range.texture(), (int) range.room());

            byte[] scratchConvert = convertImagesToBytes(readVramUploads(scratch));
            byte[] textureConvert = convertImagesToBytes(readVramUploads(texture));

            byte[] backgroundBlock = RoomParser.readBackgroundBlock(room);

            // Images
            entries.put("images/" + mapName + "/scratch", scratchConvert);
            entries.put("images/" + mapName + "/texture", textureConvert);

            // Rooms
            entries.put("rooms/" + mapName + "/background", backgroundBlock);
            entries.put("rooms/" + mapName + "/container", room);
        }

        int[] boundaries = readResidentBoundaries(fs1);

        for (int bank = 10; bank <= 13; bank++) {
            int modelRange = bank + 8;
            int texRange = bank + 3;

            byte[] blob = fs1.readSectors(pe, boundaries[modelRange], boundaries[modelRange + 1] - boundaries[modelRange]);
            byte[] tex = fs1.readSectors(pe, boundaries[texRange], boundaries[texRange + 1] - boundaries[texRange]);

            entries.put("entity/bank/" + bank + "/container", blob);
            entries.put("images/entity/bank/" + bank, convertImagesToBytes(readVramUploads(tex)));
        }

        for (int index = 22; index <= 38; index++) {
            byte[] data = fs1.readSectors(pe, boundaries[index], boundaries[index + 1] - boundaries[index]);
            entries.put("entity/actionSet/" + index, data);
        }

        byte[] pack = fs1.readSectors(pe, boundaries[2], boundaries[3] - boundaries[2]);
        entries.put("common/dataPack", pack);
        Logger.debug("PACK SIZE: " + entries.get("common/dataPack").length);

        byte[] startupResources = fs1.readSectors(pe, boundaries[3], boundaries[4] - boundaries[3]);
        byte[] objectPalettes = fs1.readSectors(pe, boundaries[4], boundaries[5] - boundaries[4]);
        byte[] effectSprites = fs1.readSectors(pe, boundaries[5], boundaries[6] - boundaries[5]); //r05
        byte[] commonSounds = fs1.readSectors(pe, boundaries[7], boundaries[8] - boundaries[7]);
        byte[] ui = fs1.readSectors(pe, boundaries[9], boundaries[10] - boundaries[9]);
        byte[] battleHud = fs1.readSectors(pe, boundaries[11], boundaries[12] - boundaries[11]); //r11
        byte[] objects = fs1.readSectors(pe, boundaries[12], boundaries[13] - boundaries[12]);
        byte[] scene = fs1.readSectors(pe, boundaries[39], boundaries[40] - boundaries[39]);
        byte[] fxTaskPrograms = fs1.readSectors(pe, boundaries[69], boundaries[70] - boundaries[69]);
        byte[] fontBlob = fs1.readSectors(pe, boundaries[72], boundaries[73] - boundaries[72]);

        entries.put("images/common/objectPalettes", convertImagesToBytes(readVramUploads(objectPalettes)));
        Logger.debug("Object Palettes Images: " + readVramUploads(objectPalettes).size());

        entries.put("common/startupResources", startupResources);
        Logger.debug("Startup Resources Size: " + startupResources.length);

        entries.put("common/fxTaskProgramsPe", fxTaskPrograms);
        Logger.debug("FX PE Programs Size: " + fxTaskPrograms.length);

        entries.put("sound/common", commonSounds);
        Logger.debug("Common Sounds Size: " + commonSounds.length);

        byte[] levelStats = Arrays.copyOfRange(pack, 0x63C0, 0x6D08);
        entries.put("battle/levelStats", levelStats);

        PSXImage hudClut = new PSXImage(304, 504, 16, 8, Arrays.copyOfRange(battleHud, 20, 276));
        PSXImage hudImage = new PSXImage(256, 480, 64, 32, Arrays.copyOfRange(battleHud, 288, 4384));

        entries.put("common/sceneAssets", objects);

        List<PSXImage> objs = readVramUploads(ui);
        objs.addAll(List.of(hudImage, hudClut));
        objs.addAll(readVramUploads(scene));

        List<PSXImage> more = readKeyedImageChain(ui, 0xABADC06CL);
        Logger.debug("MORE SIZE: " + more.size());
        objs.addAll(more);

        entries.put("images/common/objects", convertImagesToBytes(objs));
        entries.put("images/battle/textures", convertImagesToBytes(readVramUploads(effectSprites)));

        PSXImage icons = new PSXImage(272, 468, 12, 12, Arrays.copyOfRange(ui, 0xb358, 0xb358 + 288));
        PSXImage iconClut = new PSXImage(304, 478, 16, 1, Arrays.copyOfRange(ui, 0xb478, 0xb478 + 32));
        PSXImage pointer = new PSXImage(284, 468, 8, 12, Arrays.copyOfRange(ui, 0xb498, 0xb498 + 192));
        PSXImage pointerClut = new PSXImage(304, 477, 16, 1, Arrays.copyOfRange(ui, 0xb558, 0xb558 + 32));

        // At least we don't have a gallon of PCP.
        PSXImage shadow = new PSXImage(704, 64, 32, 64, Arrays.copyOfRange(ui, 0x7f18, 0x7f18 + 4096));
        PSXImage shadowClut = new PSXImage(256, 456, 64, 1, Arrays.copyOfRange(ui, 0x8f18, 0x8f18 + 128));

        // A gallon?

        List<PSXImage> font = List.of( // A literal gallon. Out of a milk jug. I don't even know where he got it from; he never leaves the-
                readTIMImage(fontBlob, 0),
                readTIMClut(fontBlob, 0),
                icons, iconClut, pointer, pointerClut, shadow, shadowClut
        );

        entries.put("text/font/images", convertImagesToBytes(font));
        entries.put("text/font/metrics", Arrays.copyOfRange(pack, 0x7160, 0x7160 + 441));

        // KAMI!?! I NEED YOU TO TELL ME THAT I CAN LEAVE THE LOOKOUT IF I WANT TO.
        byte[] exe = fs1.readFile(fs1.findFile(DISC_1_PROGRAM));
        long loadAddress = u32LE(exe, 0x18);
        int at = (int) ((NORMAL_TABLE_RAM - loadAddress) + 0x800); // Mr. Popo, you may leave the lookout if you-

        entries.put("render/normals", Arrays.copyOfRange(exe, at, ((int) (at + NORMAL_TABLE_BYTES))));

        at = (int) ((0x80092478 - loadAddress) + 0x800);
        entries.put("menu/simpleDescriptors", Arrays.copyOfRange(exe, at, at + 0x410));

        at = (int) ((0x80092888 - loadAddress) + 0x800);
        entries.put("menu/gridDescriptors", Arrays.copyOfRange(exe, at, at + 0x820));

        // BITCH DON'T TELL ME WHAT TO DO!
        int akaoDirAt = (int) (AKAO_LENGTHS_RAM - loadAddress) + 0x800;
        entries.put("sound/akao/lengths", Arrays.copyOfRange(exe, akaoDirAt, akaoDirAt + 128));

        int akaoNoteDirAt = (int) (AKAO_NOTE_LENGTHS_RAM - loadAddress) + 0x800;
        entries.put("sound/akao/noteLengths", Arrays.copyOfRange(exe, akaoNoteDirAt, akaoNoteDirAt + 22));

        int akaoPanTableAt = (int) (AKAO_PAN_TABLE_RAM - loadAddress) + 0x800;
        entries.put("sound/akao/panTable", Arrays.copyOfRange(exe, akaoPanTableAt, akaoPanTableAt + 512));

        int akaoLFOAt = (int) (AKAO_LFO_RAM - loadAddress) + 0x800;
        entries.put("sound/akao/lfo", Arrays.copyOfRange(exe, akaoLFOAt, (int) (akaoLFOAt + AKAO_LFO_BYTES)));
        Logger.debug("LFO Size: " + entries.get("sound/akao/lfo").length);

        int fxProgramsAt = (int) (FX_PROGRAMS_RAM - loadAddress) + 0x800;
        entries.put("common/fxTaskProgramsExe", Arrays.copyOfRange(exe, fxProgramsAt, (int) (fxProgramsAt + FX_PROGRAMS_BYTES)));
        Logger.debug("FX Exe Programs Size: " + entries.get("common/fxTaskProgramsExe").length);

        int weaponAt = (int) ((WEAPON_EFFECT_CODES_RAM - loadAddress) + 0x800);
        entries.put("battle/weaponEffectCodes", Arrays.copyOfRange(exe, weaponAt, weaponAt + 6));
        Logger.debug("Weapon Effect Codes Size: " + entries.get("battle/weaponEffectCodes").length);

        int animRowsAt = (int) ((BATTLE_ACTION_ANIM_ROWS_RAM - loadAddress) + 0x800);
        entries.put("battle/actionAnimRows", Arrays.copyOfRange(exe, animRowsAt, animRowsAt + 45));
        Logger.debug("Weapon Action Anim Rows Size: " + entries.get("battle/actionAnimRows").length);

        int offenseScaleAt = (int) ((BATTLE_ACTION_OFFENSE_SCALE_RAM - loadAddress) + 0x800);
        entries.put("battle/actionOffenseScale", Arrays.copyOfRange(exe, offenseScaleAt, offenseScaleAt + 9));
        Logger.debug("Weapon Action Offense Scale Size: " + entries.get("battle/actionOffenseScale").length);

        int windowsBoundsAt = (int) ((WINDOW_MODE_BOUNDS_RAM - loadAddress) + 0x800);
        entries.put("ui/windowModeBounds", Arrays.copyOfRange(exe, windowsBoundsAt, windowsBoundsAt + 16));
        Logger.debug("Window Mode Bounds Size: " + entries.get("ui/windowModeBounds").length);

        int drawTablesAt = (int) ((FX_DRAW_TABLES_RAM - loadAddress) + 0x800);
        entries.put("common/fxDrawTables", Arrays.copyOfRange(exe, drawTablesAt, (int) (drawTablesAt + 0x1F0L)));
        Logger.debug("FX Draw Table Size: " + entries.get("common/fxDrawTables").length);

        int emberTrackAt = (int) ((FX_EMBER_TRACK_RAM - loadAddress) + 0x800);
        entries.put("common/fxEmberColorTrack", Arrays.copyOfRange(exe, emberTrackAt, (int) (emberTrackAt + 0x28L)));
        Logger.debug("FX Ember Color Track Size: " + entries.get("common/fxEmberColorTrack").length);

        int constantsAt = (int) ((FX_CONSTANTS_RAM - loadAddress) + 0x800);
        entries.put("common/fxConstants", Arrays.copyOfRange(exe, constantsAt, (int) (constantsAt + 0x74L)));
        Logger.debug("FX Constant Size: " + entries.get("common/fxConstants").length);

        int soundDirAt = (int) (SOUND_DIR_RAM - loadAddress) + 0x800;
        long baseLBA = u32LE(exe, soundDirAt);

        int[] offsets = new int[251];
        for (int i = 0; i < offsets.length; i++)
            offsets[i] = u16LE(exe, soundDirAt + 4 + i * 2);

        for (int item = 0; item < 250; item++) {
            int sectors = offsets[item + 1] - offsets[item];
            if (sectors > 0) {
                String soundName = "s";
                if (item <= 9)
                    soundName = "s00" + item;
                else if (item >= 10 && item < 100)
                    soundName = "s0" + item;
                else if (item >= 100)
                    soundName = "s" + item;

                entries.put("sound/bank/" + soundName, fs1.readSectors(pe, baseLBA + offsets[item], sectors));
            }
        }

        ripMovies(fs1, fs2, entries);
        UPDHSerializer.write(outFile, entries);
    }

    public int[] readResidentBoundaries(DiscFileSystem fs) throws IOException {
        byte[] exe = fs.readFile(fs.findFile(DISC_1_PROGRAM));
        long loadAddress = u32LE(exe, 0x18);
        long at = (RESIDENT_TABLE_RAM - loadAddress) + 0x800;

        List<Integer> list = new ArrayList<>();
        while (true) {
            int v = u16LE(exe, (int) at);
            if (!list.isEmpty() && v < list.getLast()) break;
            list.add(v);
            at = at + 2;
        }

        return list.stream().mapToInt(Integer::intValue).toArray();
    }

}