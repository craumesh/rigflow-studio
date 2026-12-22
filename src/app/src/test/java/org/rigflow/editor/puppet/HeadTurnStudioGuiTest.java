package org.rigflow.editor.puppet;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.agent.AgentSession;
import org.rigflow.editor.agent.AgentTool;
import org.rigflow.editor.agent.AgentToolRegistry;
import org.rigflow.editor.agent.AgentToolResult;
import org.rigflow.editor.agent.McpJsonRpcServer;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.files.RecentPathType;
import org.rigflow.editor.hotkey.HotkeyCategory;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.panes.SplitSave;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import org.rigflow.editor.puppet.HeadTurnScenes.Picture;
import org.rigflow.editor.ui.pane.EditorPane;
import org.rigflow.editor.ui.pane.EditorView;
import org.rigflow.editor.ui.pane.EditorViewManager;
import org.rigflow.editor.ui.pane.ViewRegistry;
import org.rigflow.editor.ui.pane.WorkspaceViewDescriptor;
import org.rigflow.editor.undo.UndoManager;
import org.rigflow.test.Cleanup;
import org.rigflow.test.GuiApp;
import org.rigflow.test.GuiProjectFixture;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;
import org.lwjgl.glfw.GLFW;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertFalse;
import static org.rigflow.test.Assert.assertNotNull;
import static org.rigflow.test.Assert.assertNull;
import static org.rigflow.test.Assert.assertSame;
import static org.rigflow.test.Assert.assertThrows;
import static org.rigflow.test.Assert.assertTrue;

/** The head turn in the real editor: the button of Puppet Studio, undo, saving, the viewport, tools, and the studio panels. */
public final class HeadTurnStudioGuiTest {
    private static final String PUPPET_STUDIO = "Puppet Studio";

    private interface Body {
        void run(Path workspace) throws Exception;
    }

    /** Runs the body in a new project with a temporary folder; closes the studio panels and the project afterwards. */
    private static void editing(Body body) throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        Path ws = Files.createTempDirectory("rigflow-headturn-gui");
        Cleanup.run(() -> body.run(ws),
                HeadTurnStudioGuiTest::closePanels,
                GuiApp::newProject,
                () -> TestFixtures.deleteRecursively(ws.toFile()));
    }

    private static void closePanels() {
        GuiApp.ui(() -> {
            for (WorkspaceViewDescriptor view : ViewRegistry.allDynamicViews()) {
                EditorViewManager.collapseView(view.displayName(), false, false);
            }
            return null;
        });
        GuiApp.settle();
    }

    /** The picture in the editor's skeleton, which gets a name of its own. */
    private static SkeletonModel load(Path ws, Picture picture) {
        SkeletonModel sk = GuiApp.skeleton();
        GuiApp.ui(() -> {
            sk.name = "hero";
            HeadTurnScenes.importInto(sk, ws.resolve("layers"), picture);
            sk.setToSetupPose();
            sk.updateWorldTransform();
            EditorGlobals.tree.rebuildSkeletonTree(sk, true, true);
            return null;
        });
        GuiApp.settle();
        return sk;
    }

    private static void turn(SkeletonModel sk, float x) {
        GuiApp.ui(() -> {
            HeadTurnScenes.pose(sk, x, 0, 0);
            sk.updateWorldTransform();
            return null;
        });
        GuiApp.settle();
    }

    private static EditorPane pane(String view) {
        return EditorGlobals.ui.editorSplitPane.findPaneWithTab(view);
    }

    private static Actor panel(String view) {
        return GuiApp.ui(() -> pane(view) == null ? null : pane(view).findTab(view).content);
    }

    private static void open(WorkspaceViewDescriptor view) {
        GuiApp.ui(() -> {
            EditorViewManager.showDynamicView(view);
            return null;
        });
        GuiApp.settle();
        assertNotNull(view.displayName() + " is open", panel(view.displayName()));
    }

    // ------------------------------------------------------------------ panels

    @Test(timeout = 60000)
    public void everyStudioPanelOpens() throws Exception {
        editing(ws -> {
            List<WorkspaceViewDescriptor> views = GuiApp.ui(ViewRegistry::allDynamicViews);
            assertEquals("studio panels", 8, views.size());
            for (WorkspaceViewDescriptor view : views) open(view);
        });
    }

    @Test(timeout = 60000)
    public void anOpenPanelSurvivesRestoringTheLayoutAndCloses() throws Exception {
        editing(ws -> {
            open(ViewRegistry.findDynamicView(PUPPET_STUDIO));
            Actor before = panel(PUPPET_STUDIO);
            GuiApp.ui(() -> {
                new SplitSave(EditorGlobals.ui.editorSplitPane).applyToSplit(EditorGlobals.ui.editorSplitPane);
                EditorGlobals.ui.editorSplitPane.validate();
                return null;
            });
            GuiApp.settle();
            assertSame("the panel after restoring the layout", before, panel(PUPPET_STUDIO));
            GuiApp.ui(() -> {
                EditorPane pane = pane(PUPPET_STUDIO);
                pane.showTab(pane.findTab(PUPPET_STUDIO));
                pane.fireClose();
                return null;
            });
            GuiApp.settle();
            assertNull("the closed panel", panel(PUPPET_STUDIO));
            assertNotNull("the tree is still there", panel(EditorView.tree.itemName));
        });
    }

    private static void setAnimateMode(boolean animate) {
        if (GuiApp.ui(() -> EditorGlobals.editor.animateMode) == animate) return;
        GuiApp.click(EditorGlobals.ui.topBar.setupButton);
        GuiApp.waitFor(animate ? "animate mode" : "setup mode", 10000, () -> EditorGlobals.editor.animateMode == animate);
        GuiApp.settle();
    }

    @Test(timeout = 60000)
    public void aLayoutKeepsTheRestWhenAViewIsGone() throws Exception {
        String name = "Plugin View";
        WorkspaceViewDescriptor plugin = new WorkspaceViewDescriptor("test.plugin.view", name, name, HotkeyCategory.values()[0], () -> {
            Table table = new Table();
            table.setName(name);
            return table;
        });
        editing(ws -> Cleanup.run(() -> {
            GuiApp.ui(() -> {
                ViewRegistry.registerDynamicView(plugin);
                return null;
            });
            open(plugin);
            open(ViewRegistry.findDynamicView(PUPPET_STUDIO));
            setAnimateMode(true);
            assertTrue("the view was registered", GuiApp.ui(() -> ViewRegistry.unregisterDynamicView(plugin.id())));
            setAnimateMode(false);
            assertNotNull("Puppet Studio is open", panel(PUPPET_STUDIO));
            assertNotNull("the tree is open", panel(EditorView.tree.itemName));
            assertNull("tab of the view that is gone", GuiApp.ui(() -> pane(name)));
        }, () -> setAnimateMode(false), () -> GuiApp.ui(() -> {
            // Only a registered view can be closed.
            if (ViewRegistry.findDynamicView(plugin.id()) == null) ViewRegistry.registerDynamicView(plugin);
            EditorViewManager.collapseView(name, false, false);
            return null;
        }), () -> GuiApp.ui(() -> ViewRegistry.unregisterDynamicView(plugin.id()))));
    }

    // ------------------------------------------------------------------ the button

    private record Rig(int bones, int meshes, int warps, int bindings) {}

    private static Rig rig(SkeletonModel sk) {
        return GuiApp.ui(() -> new Rig(sk.bones.size, HeadTurnScenes.meshes(sk),
                WarpDeformerManager.all().size(), PuppetRigManager.allBindings().size()));
    }

    @Test(timeout = 60000)
    public void theButtonMakesTheHeadTurnAndUndoTakesItBack() throws Exception {
        editing(ws -> {
            SkeletonModel sk = load(ws, HeadTurnScenes.SECOND);
            open(ViewRegistry.findDynamicView(PUPPET_STUDIO));
            Rig before = rig(sk);
            assertEquals("meshes, warps, and bindings before", new Rig(before.bones(), 0, 0, 0), before);
            GuiApp.clickButton("Head Turn");
            GuiApp.settle();
            Rig made = rig(sk);
            assertTrue("meshes, warps, and bindings are made: " + made, made.meshes() > 0 && made.warps() > 0 && made.bindings() > 0);
            // The keys go to the editor, not to the panel.
            GuiApp.click(GuiApp.ui(() -> GuiApp.screen(EditorGlobals.stage.getRoot(),
                    EditorGlobals.stage.getWidth() / 2 - 150, EditorGlobals.stage.getHeight() / 2)));
            GuiApp.settle();
            GuiApp.key(GLFW.GLFW_KEY_Z, GLFW.GLFW_MOD_CONTROL);
            GuiApp.settle();
            assertEquals("after Ctrl+Z", before, rig(sk));
            GuiApp.key(GLFW.GLFW_KEY_Y, GLFW.GLFW_MOD_CONTROL);
            GuiApp.settle();
            assertEquals("after Ctrl+Y", made, rig(sk));
        });
    }

    // ------------------------------------------------------------------ the sliders

    @Test(timeout = 60000)
    public void aSliderFollowsTheMouse() throws Exception {
        editing(ws -> {
            open(ViewRegistry.findDynamicView(PUPPET_STUDIO));
            GuiApp.clickButton("Init 16");
            GuiApp.settle();
            assertEquals("first parameter", "ParamAngleX", GuiApp.ui(() -> PuppetRigManager.allParameters().getFirst().id()));
            for (float to : new float[] { 0.75f, 0.25f }) {
                Vector2[] way = GuiApp.ui(() -> {
                    Actor slider = GuiApp.visibleActors(a -> a instanceof Slider).getFirst();
                    float y = slider.getHeight() / 2;
                    return new Vector2[] { new Vector2(GuiApp.screen(slider, slider.getWidth() / 2, y)),
                            new Vector2(GuiApp.screen(slider, slider.getWidth() * to, y)) };
                });
                GuiApp.drag(way[0], way[1]);
                GuiApp.settle();
                float value = GuiApp.ui(() -> PuppetRigManager.getParameterValue("ParamAngleX"));
                float expected = to > 0.5f ? 15 : -15;
                assertTrue("ParamAngleX is " + value + " with the slider at " + to, Math.abs(value - expected) <= 1);
            }
        });
    }

    // ------------------------------------------------------------------ saving

    @Test(timeout = 60000)
    public void aHeadSavedTurnedOpensFacingFront() throws Exception {
        editing(ws -> {
            SkeletonModel sk = load(ws, HeadTurnScenes.SECOND);
            GuiApp.ui(() -> HeadTurnScenes.build(sk, 30));
            turn(sk, 30);
            float turned = GuiApp.ui(() -> offRest(HeadTurnScenes.faceWarp(sk)));
            assertTrue("the face is turned: " + turned, turned > 10.0f);
            File file = ws.resolve("head.rigflow").toFile();
            Cleanup.run(() -> {
                GuiProjectFixture.saveCurrentProjectTo(file);
                assertTrue("project opened", GuiApp.ui(() -> EditorGlobals.ui.mainMenu.openProject(new FileHandle(file))));
                GuiApp.settle();
                SkeletonModel opened = GuiApp.skeleton();
                assertFalse("the skeleton comes from the file", opened == sk);
                WarpDeformer face = GuiApp.ui(() -> HeadTurnScenes.faceWarp(opened));
                assertNotNull("face warp from the file", face);
                float off = GuiApp.ui(() -> offRest(face));
                assertTrue("face warp is off the rest grid by " + off, off <= 0.01f);
            }, () -> GuiProjectFixture.forgetRecent(RecentPathType.projectFile, false, file));
        });
    }

    private static float offRest(WarpDeformer warp) {
        return HeadTurnScenes.difference(warp.controlPoints, HeadTurnScenes.restGrid(warp));
    }

    // ------------------------------------------------------------------ the viewport

    @Test(timeout = 60000)
    public void theViewportShowsTheTurn() throws Exception {
        editing(ws -> {
            Picture picture = HeadTurnScenes.FIRST;
            SkeletonModel sk = load(ws, picture);
            GuiApp.ui(() -> HeadTurnScenes.build(sk, 30));
            turn(sk, 0);
            float faceX = picture.centerX("face");
            float faceY = (picture.topY("face") + picture.bottomY("face")) / 2;
            GuiApp.ui(() -> {
                OrthographicCamera camera = (OrthographicCamera) EditorGlobals.viewport.mainCamera;
                camera.zoom = 2.6f;
                camera.position.x = faceX;
                camera.position.y = faceY;
                camera.update();
                return null;
            });
            GuiApp.settle();
            // Bare skin between the eye, the nose, and the side hair.
            int[] cheek = pixel(88, 484);
            GuiApp.waitFor("the face image in the viewport", 20000, () -> {
                Gdx.graphics.requestRendering();
                return near(GuiApp.renderStage().rgb(cheek[0], cheek[1]), HeadTurnScenes.SKIN.getRGB());
            });
            int[] low = pixel(faceX - 161, picture.bottomY("face"));
            int[] high = pixel(faceX + 161, picture.topY("face"));
            GuiApp.Pixels front = GuiApp.renderStage();
            assertEquals("pixels that differ between two pictures of the front", 0, differences(front, GuiApp.renderStage(), low, high));
            turn(sk, 30);
            int changed = differences(front, GuiApp.renderStage(), low, high);
            int all = (high[0] - low[0]) * (high[1] - low[1]);
            assertTrue(changed + " of " + all + " pixels of the face differ at 30", changed > all / 100);
            turn(sk, 0);
            assertEquals("pixels that differ after turning back", 0, differences(front, GuiApp.renderStage(), low, high));
        });
    }

    /** Pixel of {@link GuiApp#renderStage} that shows a world point. */
    private static int[] pixel(float worldX, float worldY) {
        Vector2 window = GuiApp.world(worldX, worldY);
        return GuiApp.ui(() -> new int[] {
                Math.round(window.x * Gdx.graphics.getBackBufferWidth() / Gdx.graphics.getWidth()),
                Gdx.graphics.getBackBufferHeight() - Math.round(window.y * Gdx.graphics.getBackBufferHeight() / Gdx.graphics.getHeight()) });
    }

    private static int differences(GuiApp.Pixels a, GuiApp.Pixels b, int[] low, int[] high) {
        int count = 0;
        for (int y = low[1]; y < high[1]; y++) {
            for (int x = low[0]; x < high[0]; x++) {
                if (!near(a.rgb(x, y), b.rgb(x, y))) count++;
            }
        }
        return count;
    }

    private static boolean near(int a, int b) {
        for (int shift = 0; shift < 24; shift += 8) {
            if (Math.abs((a >> shift & 0xFF) - (b >> shift & 0xFF)) > 40) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ tools beside the editor

    @Test(timeout = 60000)
    public void toolsWorkFromAnotherThreadWithoutTouchingTheUndoHistory() throws Exception {
        editing(ws -> Cleanup.run(() -> {
            assertFalse("this is not the main thread", EditorGlobals.editor.mainThread == Thread.currentThread());
            AgentSession session = new AgentSession(ws);
            SkeletonModel sk = HeadTurnScenes.load(session, ws, HeadTurnScenes.SECOND);
            long history = GuiApp.ui(HeadTurnStudioGuiTest::undoSteps);
            HeadTurnScenes.call(session, "rig.apply_template", "{\"template\":\"VTUBER_BUST_25D\"}");
            HeadTurnScenes.call(session, "puppet.build_head_turn", "{}");
            assertNotNull("bone of the template", sk.findBone("hair_front"));
            assertNotNull("face warp", HeadTurnScenes.faceWarp(sk));
            GuiApp.checkErrors();
            long after = GuiApp.ui(HeadTurnStudioGuiTest::undoSteps);
            assertEquals("undo steps of the editor", history, after);
        }, () -> GuiApp.ui(() -> {
            ProjectSidecarStore.claimFor(EditorGlobals.editor.project);
            return null;
        })));
    }

    /** A tool that runs the given code. */
    private record TestTool(Runnable body) implements AgentTool {
        @Override
        public String name() {
            return "test.tool";
        }

        @Override
        public String category() {
            return "test";
        }

        @Override
        public String description() {
            return "Runs code of a test.";
        }

        @Override
        public String inputSchemaJson() {
            return "{\"type\":\"object\"}";
        }

        @Override
        public boolean readOnly() {
            return true;
        }

        @Override
        public AgentToolResult execute(AgentSession session, JsonValue args) {
            this.body.run();
            return AgentToolResult.success("{}");
        }
    }

    /** True when the thread waits inside a tool call, not for a class to load or the like. */
    private static boolean waitsInATool(Thread thread) {
        return thread.getState() == Thread.State.WAITING && isInATool(thread);
    }

    private static boolean isInATool(Thread thread) {
        return Arrays.stream(thread.getStackTrace()).anyMatch(f -> f.getClassName().equals(AgentToolRegistry.class.getName()));
    }

    /**
     * Makes a head turn in the editor and calls something with a session that has another project, from another thread
     * and while the main thread is busy. The call has to wait, and to leave the editor's rig as it was.
     */
    private static <T> T callBesideTheBusyEditor(Path ws, AgentSession session, Function<AgentSession, T> call) throws Exception {
        SkeletonModel sk = load(ws, HeadTurnScenes.SECOND);
        GuiApp.ui(() -> HeadTurnScenes.build(sk, 30));
        Rig made = rig(sk);
        assertTrue("the editor has warps and bindings: " + made, made.warps() > 0 && made.bindings() > 0);
        HeadTurnScenes.call(session, "project.create", "{\"name\":\"other\"}");
        assertTrue("the session has a project of its own", session.project() != EditorGlobals.editor.project);

        AtomicReference<T> result = new AtomicReference<>();
        Thread caller = new Thread(() -> result.set(call.apply(session)), "tool caller");
        caller.setDaemon(true);
        GuiApp.ui(() -> {
            ProjectSidecarStore.claimFor(EditorGlobals.editor.project);
            caller.start();
            long end = System.nanoTime() + 5_000_000_000L;
            while (!waitsInATool(caller) && ProjectSidecarStore.isSidecarOwnedBy(EditorGlobals.editor.project)) {
                assertTrue("the call waits within 5 s, it is " + caller.getState(), System.nanoTime() < end);
                Thread.onSpinWait();
            }
            assertTrue("the editor still owns the warps", ProjectSidecarStore.isSidecarOwnedBy(EditorGlobals.editor.project));
            assertEquals("warps while the call waits", made.warps(), WarpDeformerManager.forSkeleton(sk.name).size());
            assertNull("result while the editor is busy", result.get());
            return null;
        });
        caller.join(10000);
        assertFalse("the call ends", caller.isAlive());
        assertNotNull("result of the call", result.get());
        claimForTheEditor();
        assertEquals("the editor's rig afterwards", made, rig(sk));
        return result.get();
    }

    private static void claimForTheEditor() {
        GuiApp.ui(() -> {
            ProjectSidecarStore.claimFor(EditorGlobals.editor.project);
            return null;
        });
    }

    @Test(timeout = 60000)
    public void aToolWaitsForTheEditorsChange() throws Exception {
        Set<Thread> ranOn = ConcurrentHashMap.newKeySet();
        Runnable listener = () -> {
            if (isInATool(Thread.currentThread())) ranOn.add(Thread.currentThread());
        };
        editing(ws -> Cleanup.run(() -> {
            AgentSession session = new AgentSession(ws);
            AgentToolResult result = callBesideTheBusyEditor(ws, session, s -> AgentToolRegistry.invoke(s, "puppet.set_params_and_expression",
                    new JsonReader().parse("{\"param\":\"ParamAngleX\",\"value\":10}")));
            assertTrue("the tool succeeds: " + result, result.ok());

            // Taking the rig back also calls the listeners, so the session has it before they are watched.
            HeadTurnScenes.call(session, "puppet.set_params_and_expression", "{\"param\":\"ParamAngleX\",\"value\":5}");
            PuppetRigManager.addListener(listener);
            HeadTurnScenes.call(session, "puppet.set_params_and_expression", "{\"param\":\"ParamAngleX\",\"value\":15}");
            PuppetRigManager.removeListener(listener);
            assertEquals("threads of the tool", Set.of(EditorGlobals.editor.mainThread), ranOn);

            assertFalse("this is not the main thread", EditorGlobals.editor.mainThread == Thread.currentThread());
            HeadTurnScenes.call(session, "project.save", "{\"path\":\"tool.rigflow\"}");
            assertTrue("the saved file is there", Files.size(ws.resolve("tool.rigflow")) > 0);
            GuiApp.checkErrors();
        }, () -> PuppetRigManager.removeListener(listener), HeadTurnStudioGuiTest::claimForTheEditor));
    }

    @Test(timeout = 60000)
    public void readingTheStateWaitsForTheEditorsChange() throws Exception {
        editing(ws -> Cleanup.run(() -> {
            String response = callBesideTheBusyEditor(ws, new AgentSession(ws), s -> new McpJsonRpcServer(s).handleMessage(
                    "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"resources/read\",\"params\":{\"uri\":\"rigflow://project/state\"}}"));
            assertTrue("the response has a result: " + response, new JsonReader().parse(response).has("result"));
            GuiApp.checkErrors();
        }, HeadTurnStudioGuiTest::claimForTheEditor));
    }

    /** The body of a plugin's tool, on the thread of the call. */
    private static void workOnTheMainThread(SkeletonModel open) {
        AtomicReference<Thread> taskRanOn = new AtomicReference<>();
        EditorGlobals.runOnMainThreadAndWait(() -> taskRanOn.set(Thread.currentThread()));
        assertSame("thread of the task, when the call returns", EditorGlobals.editor.mainThread, taskRanOn.get());

        IllegalStateException inside = new IllegalStateException("inside");
        RuntimeException thrown = assertThrows("a task that fails", RuntimeException.class, () -> EditorGlobals.runOnMainThreadAndWait(() -> {
            throw inside;
        }));
        assertSame("cause of the exception", inside, thrown.getCause());

        EditorGlobals.runOnMainThreadAndWait(() -> {
            UndoManager.beginGroup();
            UndoManager.record(open);
            open.name = "edited";
            UndoManager.commitGroup();
        });

        CountDownLatch posted = new CountDownLatch(1);
        EditorGlobals.postToMainThread(posted::countDown);
        try {
            assertTrue("a posted task runs within 5 s while the tool waits for it", posted.await(5, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            throw new AssertionError("interrupted", e);
        }
    }

    @Test(timeout = 60000)
    public void aPluginsToolRunsOnTheThreadOfTheCall() throws Exception {
        AtomicReference<Thread> ranOn = new AtomicReference<>();
        AtomicReference<Runnable> work = new AtomicReference<>();
        TestTool tool = new TestTool(() -> {
            ranOn.set(Thread.currentThread());
            work.get().run();
        });
        editing(ws -> {
            SkeletonModel open = GuiApp.skeleton();
            String name = open.name;
            Cleanup.run(() -> {
                assertFalse("this is not the main thread", EditorGlobals.editor.mainThread == Thread.currentThread());
                AgentToolRegistry.register(tool);
                AgentSession session = new AgentSession(ws);
                int steps = GuiApp.ui(() -> {
                    UndoManager.clearHistory();
                    UndoManager.markClean();
                    return undoSteps();
                });
                assertTrue("the editor's project is saved", GuiApp.ui(UndoManager::isClean));

                work.set(() -> workOnTheMainThread(open));
                HeadTurnScenes.call(session, tool.name(), "{}");
                assertSame("thread of the tool", Thread.currentThread(), ranOn.get());
                assertEquals("name after the tool", "edited", GuiApp.ui(() -> open.name));
                assertFalse("the editor's project has unsaved changes", GuiApp.ui(UndoManager::isClean));
                assertEquals("undo steps of the editor", steps + 1, (int) GuiApp.ui(HeadTurnStudioGuiTest::undoSteps));
                GuiApp.ui(() -> {
                    UndoManager.undo();
                    return null;
                });
                assertEquals("name after undo", name, GuiApp.ui(() -> open.name));

                ranOn.set(null);
                work.set(() -> { });
                HeadTurnScenes.call(session, "workflow.run_recipe",
                        "{\"recipeJson\":\"{\\\"name\\\":\\\"r\\\",\\\"steps\\\":[{\\\"tool\\\":\\\"test.tool\\\",\\\"args\\\":{}}]}\"}");
                assertSame("thread of the tool in a recipe", Thread.currentThread(), ranOn.get());
                GuiApp.checkErrors();
            }, () -> AgentToolRegistry.unregister(tool.name()), () -> GuiApp.ui(() -> {
                open.name = name;
                UndoManager.clearHistory();
                UndoManager.markClean();
                return null;
            }), HeadTurnStudioGuiTest::claimForTheEditor);
        });
    }

    /** Recorded steps, counting changes that are not a step yet. */
    private static int undoSteps() throws ReflectiveOperationException {
        UndoManager.commitGroup();
        Field history = UndoManager.class.getDeclaredField("undoHistory");
        history.setAccessible(true);
        Object value = history.get(null);
        Field stack = value.getClass().getDeclaredField("undoStack");
        stack.setAccessible(true);
        return ((Array<?>) stack.get(value)).size;
    }
}
