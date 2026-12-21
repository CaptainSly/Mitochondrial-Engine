package com.duckcraftian.upf.engine;

import com.duckcraftian.upf.UPF;
import com.duckcraftian.upf.engine.system.EntryPoint;
import com.duckcraftian.upf.pe.AyaStats;
import com.duckcraftian.upf.pe.PEPad;
import com.duckcraftian.upf.pe.ParasiteEve;
import com.duckcraftian.upf.pe.audio.PEAudio;
import com.duckcraftian.upf.pe.disc.PERipper;
import com.duckcraftian.upf.pe.disc.RoomParser;
import com.duckcraftian.upf.pe.effects.EffectAssets;
import com.duckcraftian.upf.pe.effects.EffectProgram;
import com.duckcraftian.upf.pe.effects.EffectTaskRunner;
import com.duckcraftian.upf.pe.effects.ProcessManager;
import com.duckcraftian.upf.pe.gfx.*;
import com.duckcraftian.upf.pe.gfx.video.PEMoviePlayer;
import com.duckcraftian.upf.pe.item.PEInventory;
import com.duckcraftian.upf.pe.menu.*;
import com.duckcraftian.upf.pe.rooms.PSXViewport;
import com.duckcraftian.upf.pe.rooms.Room;
import com.duckcraftian.upf.pe.rooms.RoomLoader;
import com.duckcraftian.upf.pe.script.ScriptVM;
import com.duckcraftian.upf.ps1.data_types.PSXImage;
import com.duckcraftian.upf.ps1.disc.DiscFileSystem;
import com.duckcraftian.upf.system.Utils;
import com.duckcraftian.upf.utils.input.Input;
import org.lwjgl.sdl.SDLScancode;
import org.tinylog.Logger;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.duckcraftian.upf.pe.ParasiteEve.AYA_STATS;
import static com.duckcraftian.upf.pe.ParasiteEve.PEAUDIO;
import static com.duckcraftian.upf.pe.disc.SquareImageParser.convertBytesToImages;
import static com.duckcraftian.upf.pe.disc.SquareImageParser.findKeyedAssetTable;
import static com.duckcraftian.upf.serialization.UPDHSerializer.getStreamedData;
import static com.duckcraftian.upf.system.DataTypeHelper.*;
import static org.lwjgl.sdl.SDLGamepad.*;

public class Game implements EntryPoint {

    private PERenderer renderer;
    private List<PSXViewport> viewports;
    private PEMoviePlayer moviePlayer;
    private String[] movies;

    private PECamera camera;
    private PERipper ripper;

    private Room room;

    private boolean paused;

    public Path imageFile;

    private boolean confirmPressed = false;
    private boolean upPressed = false;
    private boolean downPressed = false;

    public Game() {
        UPF.REGISTRY_MANAGER.createNamespace(ParasiteEve.NAMESPACE);
    }

    // 30Hz Update Accumulator
    private float accumulator = 0;
    private final float TICK = 1f / 30;

    @Override
    public void init() {
        viewports = new ArrayList<>();
        renderer = new PERenderer();

        imageFile = UPF.getEngineFolder("data").resolve("pe.udh");
        if (!Files.exists(imageFile)) {
            DiscFileSystem dfs = null, dfs2 = null;
            try {
                dfs = new DiscFileSystem("pe_disc_1");
                dfs2 = new DiscFileSystem("pe_disc_2");
                ripper = new PERipper();
                ripper.ripImages(dfs, dfs2, imageFile);

            } catch (URISyntaxException | IOException e) {
                throw new RuntimeException(e);
            } finally {
                if (dfs != null) dfs.onDispose();
                if (dfs2 != null) dfs2.onDispose();
            }
        }

        PEAUDIO = new PEAudio();
        AYA_STATS = new AyaStats();
        try {
            PEAUDIO.init(imageFile);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        try {
            byte[] fontImages = getStreamedData(imageFile, "text/font/images");
            for (PSXImage image : convertBytesToImages(fontImages))
                renderer.upload(image);

            byte[] fontMetrics = getStreamedData(imageFile, "text/font/metrics");
            byte[] normals = getStreamedData(imageFile, "render/normals");
            byte[] levelStats = getStreamedData(imageFile, "battle/levelStats");
            byte[] dataPack = getStreamedData(imageFile, "common/dataPack");
            byte[] weaponEffectCodes = getStreamedData(imageFile, "battle/weaponEffectCodes");
            byte[] actionAnimRows = getStreamedData(imageFile, "battle/actionAnimRows");
            byte[] actionOffenseScale = getStreamedData(imageFile, "battle/actionOffenseScale");
            byte[] fxTaskProgramsExe = getStreamedData(imageFile, "common/fxTaskProgramsExe");
            byte[] fxTaskProgramsPe = getStreamedData(imageFile, "common/fxTaskProgramsPe");
            byte[] startupResources = getStreamedData(imageFile, "common/startupResources");
            byte[] fxDrawTables = getStreamedData(imageFile, "common/fxDrawTables");
            byte[] fxEmberColorTrack = getStreamedData(imageFile, "common/fxEmberColorTrack");
            byte[] fxConstants = getStreamedData(imageFile, "common/fxConstants");

            EffectProgram.loadAll(fxTaskProgramsExe, fxTaskProgramsPe);
            ProcessManager.loadExePrograms();
            EffectAssets.load(startupResources);
            EffectAssets.drawTable = fxDrawTables;
            EffectAssets.fxConstants = fxConstants;
            EffectAssets.emberColorTrack = fxEmberColorTrack;
            ProcessManager.handlers[85] = new EffectTaskRunner();

            byte[] windowBounds = getStreamedData(imageFile, "ui/windowModeBounds");
            for (int i = 0; i < 8; i++) {
                PEHud.windowBounds[i] = u16LE(windowBounds, i * 2);
            }

            byte[] menuSimpleData = getStreamedData(imageFile, "menu/simpleDescriptors");
            MenuWidget.SIMPLE = new int[0x41 * 4];
            for (int i = 0; i < 0x41; i++) {
                MenuWidget.SIMPLE[4 * i] = s32LE(menuSimpleData, 16 * i);
                MenuWidget.SIMPLE[4 * i + 1] = s32LE(menuSimpleData, 16 * i + 4);
                MenuWidget.SIMPLE[4 * i + 2] = s32LE(menuSimpleData, 16 * i + 8);
                MenuWidget.SIMPLE[4 * i + 3] = s32LE(menuSimpleData, 16 * i + 12);
            }

            Logger.debug("Row 1 of Simple: " + MenuWidget.SIMPLE[4] + ", " + MenuWidget.SIMPLE[5] + ", " + MenuWidget.SIMPLE[6] + ", " + MenuWidget.SIMPLE[7]);

            byte[] gridData = getStreamedData(imageFile, "menu/gridDescriptors");
            for (int i = 0; i < 0x41 * 8; i++) {
                MenuWidget.GRID[i] = s32LE(gridData, 4 * i);
            }

            StringBuilder sb = new StringBuilder();
            sb.append("GRID[40..47]: ");
            for (int i = 0; i < 8; i++)
                sb.append(" [" + (40 + i) + "]: " + MenuWidget.GRID[40 + i]);

            Logger.debug(sb.toString());
            sb.delete(0, sb.length());

            sb.append("GRID[48..55]: ");
            for (int i = 0; i < 8; i++)
                sb.append(" [" + (i + 48) + "]: " + MenuWidget.GRID[48 + i]);

            Logger.debug(sb.toString());

            MenuPanel.setWindowColor(0x404040);

            MenuInput.initQueue();
            MenuWidget.initPool();

            PEText.metrics = fontMetrics;
            AYA_STATS.levelStats = levelStats;
            AYA_STATS.dataPack = dataPack;
            AYA_STATS.weaponEffectCodes = weaponEffectCodes;
            AYA_STATS.actionAnimRows = actionAnimRows;
            AYA_STATS.actionOffenseScale = actionOffenseScale;

            MenuText.resetDrawState();
            PEInventory.initItemGrid();
            MenuWidget.initStateBuffer();
            PEInventory.newGameInventory();

            PEModel.normals = new int[240 * 3];
            for (int i = 0; i < 240; i++) {
                PEModel.normals[3 * i] = s16LE(normals, 8 * i);
                PEModel.normals[3 * i + 1] = s16LE(normals, 8 * i + 2);
                PEModel.normals[3 * i + 2] = s16LE(normals, 8 * i + 4);
            }

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        ScriptVM.movieStarter = m -> playMovie(movieName(m), false, false);

        loadMap("m366");
    }

    public void loadMap(String mapName) {
        try {
            ProcessManager.roomTeardown();
            room = RoomLoader.loadRoom(imageFile, mapName);
            ProcessManager.roomSetup();
            viewports = room.viewports();
            camera = new PECamera(viewports.get(0));
            PEAUDIO.camera = camera;

            renderer.setCameraPosition(camera.getCamX(), camera.getCamY());


            byte[] objectPalettes = getStreamedData(imageFile, "images/common/objectPalettes");
            for (PSXImage image : convertBytesToImages(objectPalettes))
                renderer.upload(image);


            SceneDim.resetForRoom();
            renderer.upload(room);

            Logger.debug("Loading map: " + mapName);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

    }

    public void playMovie(String name, boolean canSkip, boolean blocking) {
        Logger.debug("Playing Movie: " + name);
        try {
            moviePlayer = new PEMoviePlayer();
            moviePlayer.start(getStreamedData(imageFile, "movies/" + name), PEAUDIO.source, canSkip);
            moviePlayer.blocking = blocking;
            ScriptVM.movieElapsed = moviePlayer.elapsed();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void update(float delta) {

        if (ScriptVM.takeBattleTextureLoading())
            loadBattleTextures();

        if (moviePlayer != null) {
            moviePlayer.step();
            if (moviePlayer.skippable && (Input.isKeyJustDown(SDLScancode.SDL_SCANCODE_F) || Input.isKeyJustDown(SDLScancode.SDL_SCANCODE_ESCAPE))) {
                moviePlayer.done = true;
            }

            if (moviePlayer.done) {
                moviePlayer.stop();
                moviePlayer = null;
                ScriptVM.movieElapsed = -1;
            } else {
                ScriptVM.movieElapsed = moviePlayer.elapsed();
            }

            if (moviePlayer != null && moviePlayer.blocking) return;
        }

        if (moviePlayer == null && !ScriptVM.openMessages.isEmpty()) {
            if (Input.isKeyJustDown(SDLScancode.SDL_SCANCODE_K) || (Input.doesPlayerExist(0) && Input.isControllerButtonJustDown(0, SDL_GAMEPAD_BUTTON_SOUTH)))
                confirmPressed = true;

            if (Input.isKeyJustDown(SDLScancode.SDL_SCANCODE_W) || (Input.doesPlayerExist(0) && Input.isControllerButtonJustDown(0, SDL_GAMEPAD_BUTTON_DPAD_UP)))
                upPressed = true;

            if (Input.isKeyJustDown(SDLScancode.SDL_SCANCODE_S) || (Input.doesPlayerExist(0) && Input.isControllerButtonJustDown(0, SDL_GAMEPAD_BUTTON_DPAD_DOWN)))
                downPressed = true;
        }

        if (Input.isKeyJustDown(SDLScancode.SDL_SCANCODE_P))
            paused = !paused;

        if (Input.isKeyJustDown(SDLScancode.SDL_SCANCODE_F8))
            ScriptVM.dumpActors(camera);


        if (!paused) {
            accumulator += delta;
            while (accumulator >= TICK) {
                accumulator -= TICK;
                tick();
            }
        }
    }

    public void tick() {

        // Player Pad Control
        PEPad.poll();
        int pad = PEPad.bits;


        if (confirmPressed) {
            ScriptVM.confirm();
            confirmPressed = false;
        }

        if (upPressed) {
            ScriptVM.moveChoice(-1);
            upPressed = false;
        }

        if (downPressed) {
            ScriptVM.moveChoice(1);
            downPressed = false;
        }

        if (moviePlayer != null) pad = 0;
        ScriptVM.pad = pad;
        PEAUDIO.newFrame();
        ScriptVM.runAll();

        ScriptVM.updateBattle();
        if ((ScriptVM.gameStateFlags & 2) == 0 && (ScriptVM.loopFlags & 0x200) == 0) {
            int result = MenuFrame.run();
            if (result != 0) {
                ScriptVM.gameStateFlags &= ~4;
                SceneDim.beginSceneLoad();
                ScriptVM.loopFlags = ScriptVM.loopFlags & ~0x9000;
            }
        }

        PSXImage pendingEffect = EffectAssets.takePageUpload();
        if (pendingEffect != null) renderer.upload(pendingEffect);

        EffectTaskRunner.currentView = viewports.get(ScriptVM.viewportIndex);

        EffectTaskRunner.effectVertices.clear();
        ProcessManager.runBatch();
        ProcessManager.runPrimary();

        PEHud.opaque.clear();
        PEHud.semi.clear();
        PEHud.lines.clear();
        PEHud.additive.clear();
        PEHud.subtract.clear();
        MenuWidget.updateAndDraw();

        boolean changed = ScriptVM.stepBackgroundAnimations(ScriptVM.viewportIndex);
        boolean dirty = ScriptVM.takeBackgroundDirty();

        if (changed || dirty)
            renderer.upload(RoomParser.parseBackgroundBlock(room.background(), ScriptVM.viewportIndex));

        ScriptVM.stepFade();
        ScriptVM.checkAutoFadeIn();
        ScriptVM.stepMessages();

        List<Integer> allDialogue = new ArrayList<>();
        for (int id : ScriptVM.openMessages) {
            List<int[]> sections = ScriptVM.messageSections.get(id);
            int[] verts = sections.get(ScriptVM.messageSection.get(id));
            allDialogue.addAll(Utils.intArrayToList(verts));

            int[] choice = ScriptVM.messageChoices.get(id).get(ScriptVM.messageSection.get(id));
            if (choice[0] > 0)
                PEText.addPointer(allDialogue, choice[1], choice[2] + ScriptVM.messageCursor.get(id) * 12);
        }
        renderer.uploadText(Utils.intListToArray(allDialogue));

        int token = ScriptVM.takePendingRoom();
        if (token != 0) {
            loadMap(String.format("m%03d", ParasiteEve.mapFromToken(token)));
            return;
        }

        if (ScriptVM.viewportChanged) {
            ScriptVM.viewportChanged = false;
            camera.setViewport(viewports.get(ScriptVM.viewportIndex));
            renderer.upload(room.models(), viewports.get(ScriptVM.viewportIndex));
            renderer.upload(RoomParser.parseBackgroundBlock(room.background(), ScriptVM.viewportIndex));
        }

        int[] scroll = ScriptVM.takePendingScroll();
        if (scroll != null) {
            camera.beginScroll(scroll[0], scroll[1], scroll[2], scroll[3] == 1);
        }

        camera.step();

        if ((ScriptVM.gameStateFlags & 4) == 0) {
            for (ScriptVM vm : ScriptVM.getActors())
                vm.advanceAnim();
        }

        ScriptVM player = ScriptVM.getPlayer();
        if ((player != null) && camera.canFollow() && !ScriptVM.cameraFrozen) {
            int x = player.getPosX() >> 16;
            int y = player.getPosY() >> 16;
            int z = player.getPosZ() >> 16;
            camera.follow(x, y, z);
        }

        renderer.upload(room.models(), viewports.get(ScriptVM.viewportIndex));

        SceneDim.applyScreenTint();

        if (ScriptVM.battleModeState == 1) {
            PSXViewport half = viewports.get(ScriptVM.viewportIndex);
            int tx = renderer.getTargetScreenX() + half.width() / 2 - camera.getCamX();
            int ty = renderer.getTargetScreenY() + half.height() / 2 - camera.getCamY();
            PEHud.addTargetOverlay(tx, ty, ScriptVM.isTargetOutOfRange());
        }

        if ((ScriptVM.gameStateFlags & 2) != 0 && (ScriptVM.battleEscapeFlag != 0)) PEHud.buildPlayerPanel();
        renderer.uploadHud(Utils.intListToArray(PEHud.opaque), Utils.intListToArray(PEHud.semi), Utils.intListToArray(PEHud.lines), Utils.intListToArray(PEHud.additive), Utils.intListToArray(PEHud.subtract));
    }

    @Override
    public void render() {

        if (moviePlayer != null) {
            moviePlayer.draw(renderer);
            return;
        }

        renderer.setCameraPosition(camera.getCamX(), camera.getCamY());
        renderer.onRender(viewports);
    }

    private void loadBattleTextures() {
        try {
            byte[] data = getStreamedData(imageFile, "images/battle/textures");
            List<PSXImage> images = convertBytesToImages(data);
            images.forEach(renderer::upload);

            // Room Effect Images, cause ya know, kinda need them fuckers loaded to display them...
            byte[] container = ScriptVM.getRoomContainer();
            long key = 0x73DECD80L;
            while (true) {
                int at = findKeyedAssetTable(container, key);
                if (at == -1) break;

                long source = u32LE(container, at + 4);
                long geometry = u32LE(container, at + 8);

                int start = (int) (at + (source & 0xFFFFFF));
                int height = (int) ((source >> 24) & 0xFF);
                if (height == 0) height = 256;

                int width = (int) (geometry & 0x3FF);
                int x = (int) ((geometry >> 10) & 0x7FF);
                int y = (int) (geometry >> 21);

                byte[] pixels = Arrays.copyOfRange(container, start, start + (width * 2 * height));
                renderer.upload(new PSXImage(x, y, width, height, pixels));
                Logger.debug("ROOM FX Image: " + (u8(container, at + 3)) + ", x: " + x + ", y: " + y + ", width: " + width + ", height: " + height);

                key += 4;
            }

        } catch (IOException e) {
            throw new RuntimeException(e);
        }

    }

    private String movieName(int idx) {
        if (movies == null) {
            try {
                movies = new String(getStreamedData(imageFile, "movies/names"), StandardCharsets.UTF_8).split("\n");
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }

        return movies[idx];
    }

    @Override
    public void resize(int width, int height) {

    }

    @Override
    public void onDispose() {
        if (moviePlayer != null)
            moviePlayer.onDispose();

        renderer.onDispose();
    }

}