package com.ownProject.rigflow.editor.hotkey;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.files.AtomicFiles;
import com.ownProject.rigflow.editor.files.UserDataBackups;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.KeyboardLayout;
import com.ownProject.rigflow.editor.action.ActionContextFlags;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.action.EditorActionRegistry;
import com.ownProject.rigflow.editor.app.DiagnosticContext;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.MessageDetailsDialog;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class HotkeyManager {
    static final boolean isMac = EditorGlobals.isMac;
    private Array<HotkeyBinding> bindings;
    private final EditorActionRegistry editorActionRegistry = new EditorActionRegistry();
    private boolean isUpdating;
    private Array<String> errors = new Array<>();
    private int invalidActionCount;
    private boolean isFirstError = true;

    public HotkeyManager() {
        try {
            KeyboardLayout.loadLayouts("input/keyboard-layouts.txt");
        }
        catch (Throwable e) {
            throw new RuntimeException("Error reading keyboard layouts.", e);
        }
        FileHandle defaultFile = Gdx.files.internal("input/hotkeys.txt");
        FileHandle userFile = new FileHandle(EditorGlobals.getUserDataFile("hotkeys.txt"));
        if (EditorGlobals.prefs.hotkeysVersion <= 2) {
            if (!EditorGlobals.editor.headlessFlag) {
                EditorGlobals.logDebug("Resetting hotkeys (new version).");
            }
            if (userFile.exists()) {
                // also reached when prefs.json could not be read: keep the user's hotkeys before replacing them
                try {
                    this.backupFile(userFile);
                }
                catch (Throwable e) {
                    EditorGlobals.logError("Unable to copy the hotkeys file, it is left as it is and the default hotkeys are used this session: " + userFile.file().getAbsolutePath(), e);
                    try {
                        this.bindings = this.parseHotkeys(defaultFile);
                    }
                    catch (Throwable defaultsError) {
                        EditorGlobals.logError("Error reading hotkey file: " + defaultFile.path(), defaultsError);
                        this.bindings = new Array<>();
                    }
                    return;
                }
            }
            userFile.delete();
            this.resetToDefaults(defaultFile, userFile);
            EditorGlobals.prefs.hotkeysVersion = 14;
            EditorGlobals.prefs.save();
        } else if (!userFile.exists()) {
            this.resetToDefaults(defaultFile, userFile);
        } else if (EditorGlobals.prefs.hotkeysVersion != 14) {
            if (EditorGlobals.prefs.hotkeysDefault) {
                if (!EditorGlobals.editor.headlessFlag) {
                    EditorGlobals.logWarning("Resetting hotkeys (new defaults).");
                }
                userFile.delete();
                this.resetToDefaults(defaultFile, userFile);
            } else if (!EditorGlobals.editor.headlessFlag) {
                EditorGlobals.logInfo("Updating hotkeys.");
            }
            this.isUpdating = true;
            EditorGlobals.prefs.hotkeysVersion = 14;
            EditorGlobals.prefs.save();
            this.backupFile(userFile);
        }
        try {
            this.bindings = this.parseHotkeys(userFile);
            EditorGlobals.prefs.hotkeysDefault = true;
            if (this.errors.notEmpty() && this.errors.size == this.invalidActionCount) {
                this.showToast(EditorGlobals.localize("Warning: Some hotkeys were not recognized."));
            } else if (this.errors.size == 1) {
                this.showErrorDialog(EditorGlobals.localize("Hotkey Error"), EditorGlobals.localize("An error occurred reading hotkeys.txt:"), this.errors.toString("\n"));
            } else if (this.errors.size > 1) {
                this.showErrorDialog(EditorGlobals.localize("Hotkey Error"), EditorGlobals.localize("Errors occurred reading hotkeys.txt:"), this.errors.toString("\n"));
            } else if (userFile != defaultFile) {
                try {
                    this.mergeAndWrite(defaultFile, userFile);
                }
                catch (Throwable e) {
                    if (!EditorGlobals.editor.headlessFlag) {
                        EditorGlobals.logError("Error adding missing hotkeys to: " + userFile, e);
                    }
                }
            }
            EditorGlobals.prefs.save();
        }
        catch (Throwable e) {
            if (!EditorGlobals.editor.headlessFlag) {
                EditorGlobals.logError("Error reading hotkey file: " + userFile.file().getAbsolutePath(), e);
            }
            this.bindings = new Array<>();
        }
    }

    private void resetToDefaults(FileHandle defaultFile, FileHandle userFile) {
        EditorGlobals.prefs.hotkeysDefault = true;
        try {
            this.bindings = this.parseHotkeys(defaultFile);
            this.mergeAndWrite(defaultFile, userFile);
        }
        catch (Throwable e) {
            if (!EditorGlobals.editor.headlessFlag) {
                EditorGlobals.logError("Error reading hotkey file: " + userFile.file().getAbsolutePath(), e);
            }
            this.bindings = new Array<>();
        }
    }

    private void backupFile(FileHandle sourceFile) {
        UserDataBackups.backup(sourceFile, "hotkeys-", ".txt");
    }

    public void addMissingHotkeys() {
        FileHandle defaultFile = Gdx.files.internal("input/hotkeys.txt");
        FileHandle userFile = new FileHandle(EditorGlobals.getUserDataFile("hotkeys.txt"));
        try {
            this.mergeAndWrite(defaultFile, userFile);
        }
        catch (Throwable e) {
            if (EditorGlobals.editor.headlessFlag) return;
            EditorGlobals.logError("Error adding missing hotkeys to: " + userFile, e);
        }
    }

    private void mergeAndWrite(FileHandle defaultFile, FileHandle userFile) throws IOException {
        Array<HotkeyBinding> defaultBindings = this.parseHotkeys(defaultFile);
        Array<HotkeyBinding> missingBindings = new Array<>(defaultBindings);
        for (HotkeyBinding existingBinding : this.bindings) {
            for (int j = missingBindings.size - 1; j >= 0; --j) {
                if (missingBindings.get(j).editorAction != existingBinding.editorAction) continue;
                missingBindings.removeIndex(j);
            }
        }
        if (missingBindings.notEmpty()) {
            String missingList = (missingBindings.toString("\n") + "\n").replace(": \n", ": <not mapped>\n").trim();
            if (!EditorGlobals.editor.headlessFlag) {
                EditorGlobals.logInfo("New hotkeys are available:\n" + missingList);
            }
            if (!this.isUpdating) {
                this.showToast(EditorGlobals.localize("New hotkeys are available."));
            }
            this.backupFile(userFile);
        }
        for (HotkeyBinding missingBinding : missingBindings) {
            if (this.findConflict(this.bindings, missingBinding) != null) {
                missingBinding.keyCode = 0;
                missingBinding.keyChar = '\u0000';
                missingBinding.shift = false;
                missingBinding.ctrl = false;
                missingBinding.alt = false;
                missingBinding.keyName = null;
            }
            this.bindings.add(missingBinding);
        }
        if (userFile.exists() && HotkeyFileFormat.isLegacy(HotkeyManager.readHotkeyText(userFile))) {
            this.backupFile(userFile);
        }
        String newline = EditorGlobals.getRequiredProperty("line.separator");
        String section = null;
        EditorAction lastAction = null;
        StringWriter out = new StringWriter();
        for (String headerLine : HotkeyFileFormat.HEADER) {
            out.write(headerLine);
            out.write(newline);
        }
        for (HotkeyBinding defaultBinding : defaultBindings) {
            if (defaultBinding.editorAction == lastAction) continue;
            lastAction = defaultBinding.editorAction;
            if (section == null || !defaultBinding.section.equals(section)) {
                section = defaultBinding.section;
                out.write(newline);
                out.write(HotkeyFileFormat.formatSection(section));
                out.write(newline);
            }
            List<String> keys = new ArrayList<String>();
            for (HotkeyBinding binding : this.bindings) {
                if (binding.keyName == null || !binding.editorAction.name.equals(defaultBinding.editorAction.name)) continue;
                keys.add(this.formatKey(binding));
            }
            out.write(HotkeyFileFormat.formatLine(defaultBinding.editorAction.name, keys));
            out.write(newline);
        }
        AtomicFiles.write(userFile.file(), out.toString().getBytes(StandardCharsets.UTF_8));
        for (HotkeyBinding userBinding : this.bindings) {
            boolean isDefault = false;
            for (HotkeyBinding hotkeyBinding : defaultBindings) {
                if (hotkeyBinding.keyCode == userBinding.keyCode && hotkeyBinding.keyChar == userBinding.keyChar && hotkeyBinding.editorAction == userBinding.editorAction && hotkeyBinding.ctrl == userBinding.ctrl && hotkeyBinding.shift == userBinding.shift && hotkeyBinding.alt == userBinding.alt) {
                    isDefault = true;
                    break;
                }
            }
            if (!isDefault) {
                EditorGlobals.prefs.hotkeysDefault = false;
                break;
            }
        }
        if (!EditorGlobals.prefs.hotkeysDefault && !EditorGlobals.editor.headlessFlag) {
            EditorGlobals.logInfo("Using customized hotkeys.");
        }
    }

    /**
     * Reads a hotkeys file as UTF-8. When a file is not valid UTF-8, falls back to the platform default charset for legacy files
     * (MS949 on a Korean Windows) and is read with native.encoding instead.
     */
    static String readHotkeyText(FileHandle file) {
        byte[] bytes = file.readBytes();
        try {
            return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
        }
        catch (CharacterCodingException notUtf8) {
            EditorGlobals.logInfo("Hotkeys file is not UTF-8, reading it as " + System.getProperty("native.encoding") + ": " + file.path());
            return new String(bytes, Charset.forName(System.getProperty("native.encoding")));
        }
    }

    private Array<HotkeyBinding> parseHotkeys(FileHandle file) throws IOException {
        Array<HotkeyBinding> result = new Array<>(128);
        BufferedReader reader = new BufferedReader(new StringReader(HotkeyManager.readHotkeyText(file)));
        try {
            String section = "";
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (HotkeyFileFormat.isSkipped(line)) continue;
                String sectionName = HotkeyFileFormat.sectionName(line);
                if (sectionName != null) {
                    section = sectionName;
                    continue;
                }
                String[] actionAndKeys = HotkeyFileFormat.splitAction(line);
                EditorAction action = this.editorActionRegistry.findAction(actionAndKeys[0].toUpperCase(Locale.ROOT));
                if (action == null) {
                    ++this.invalidActionCount;
                    this.addError(EditorGlobals.localize("Invalid action") + ": " + actionAndKeys[0]);
                    continue;
                }
                List<String> keys = HotkeyFileFormat.splitKeys(actionAndKeys[1]);
                if (keys.isEmpty()) {
                    HotkeyBinding unmapped = new HotkeyBinding();
                    unmapped.section = section;
                    unmapped.editorAction = action;
                    result.add(unmapped);
                    continue;
                }
                for (String key : keys) {
                    HotkeyBinding binding = this.parseKey(key, line, section, action);
                    if (binding == null) continue;
                    HotkeyBinding conflict = this.findConflict(result, binding);
                    if (conflict != null) {
                        this.addError(EditorGlobals.localizeFormat("Duplicate actions for %1", binding.toDisplayString(isMac)) + ": " + binding.editorAction.name + ", " + conflict.editorAction.name);
                        continue;
                    }
                    result.add(binding);
                }
            }
        }
        finally {
            StreamUtils.closeQuietly(reader);
        }
        return result;
    }

    /** Parses one key such as "ctrl + shift + Z" or "','". Returns null (after reporting an error) when it is invalid. */
    private HotkeyBinding parseKey(String key, String line, String section, EditorAction action) {
        HotkeyBinding binding = new HotkeyBinding();
        binding.section = section;
        binding.editorAction = action;
        List<String> parts = HotkeyFileFormat.splitKeyParts(key);
        if (parts.isEmpty()) {
            this.addError(EditorGlobals.localize("Invalid key name") + ": " + key);
            return null;
        }
        for (int j = 0; j < parts.size() - 1; ++j) {
            String modifier = parts.get(j).toUpperCase(Locale.ROOT);
            if (modifier.equals("SHIFT")) {
                binding.shift = true;
            } else if (modifier.equals("CTRL") || modifier.equals("CMD")) {
                binding.ctrl = true;
            } else if (modifier.equals("ALT") || modifier.equals("OPT")) {
                binding.alt = true;
            } else {
                this.addError(EditorGlobals.localizeFormat("Unknown modifier '%1'", modifier) + ": " + line);
            }
        }
        String keyName = parts.get(parts.size() - 1);
        binding.keyName = keyName;
        if (keyName.startsWith("'") && keyName.endsWith("'")) {
            if (keyName.length() != 3) {
                this.addError(EditorGlobals.localize("Invalid character") + ": " + keyName);
                return null;
            }
            binding.keyChar = Character.toUpperCase(keyName.charAt(1));
            binding.keyName = "" + binding.keyChar;
            return binding;
        }
        // Every hotkeys file, the default one included, names keys by their position on a QWERTY keyboard.
        keyName = EditorGlobals.advancedPrefs.keyboardType.primaryMap.get(keyName, keyName);
        binding.keyName = keyName.length() > 1 ? keyName.substring(0, 1) + keyName.substring(1).replace('_', ' ').toLowerCase(Locale.ROOT) : keyName;
        keyName = keyName.toUpperCase(Locale.ROOT);
        if (keyName.equals("DELETE")) {
            keyName = "FORWARD_DEL";
        }
        if (keyName.length() == 1 && keyName.charAt(0) >= '0' && keyName.charAt(0) <= '9') {
            keyName = "NUM_" + keyName;
        }
        try {
            binding.keyCode = (Integer)Keys.class.getField(keyName).get(null);
        }
        catch (Throwable e) {
            this.addError(EditorGlobals.localize("Invalid key name") + ": " + binding.keyName);
            return null;
        }
        return binding;
    }

    /** Formats a binding the way hotkeys.txt stores it, e.g. "ctrl + shift + Z" or "','". */
    private String formatKey(HotkeyBinding binding) {
        StringBuilder key = new StringBuilder();
        if (binding.ctrl) {
            key.append(isMac ? "cmd" : "ctrl").append(" + ");
        }
        if (binding.shift) {
            key.append("shift + ");
        }
        if (binding.alt) {
            key.append(isMac ? "opt" : "alt").append(" + ");
        }
        if (binding.keyChar != '\u0000') {
            key.append('\'').append(binding.keyChar).append('\'');
        } else {
            // keyName holds the display spelling ("Left bracket"); the layout maps the LEFT_BRACKET spelling.
            String keyName = binding.keyName.toUpperCase(Locale.ROOT).replace(' ', '_');
            key.append(EditorGlobals.advancedPrefs.keyboardType.toQwertyKey(keyName).toUpperCase(Locale.ROOT).replace(' ', '_'));
        }
        return key.toString();
    }

    private HotkeyBinding findConflict(Array<HotkeyBinding> list, HotkeyBinding binding) {
        int size = list.size;
        for (int j = 0; j < size; ++j) {
            HotkeyBinding existing = list.get(j);
            if (existing.keyName == null || existing.keyCode != binding.keyCode || existing.keyChar != binding.keyChar || existing.editorAction.context != ActionContextFlags.BOTH && binding.editorAction.context != ActionContextFlags.BOTH && existing.editorAction.context != binding.editorAction.context || existing.ctrl != binding.ctrl || existing.shift != binding.shift || existing.alt != binding.alt) continue;
            return existing;
        }
        return null;
    }

    private void addError(String message) {
        if (this.isFirstError) {
            this.isFirstError = false;
            if (!EditorGlobals.editor.headlessFlag) {
                EditorGlobals.logError("Error reading hotkeys.txt file:");
            }
        }
        if (!EditorGlobals.editor.headlessFlag) {
            EditorGlobals.logInfo(message);
        }
        if (!this.isUpdating) {
            this.errors.add(message);
        }
    }

    private void showErrorDialog(String title, String message, String details) {
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        new MessageDetailsDialog(title, message, details, false, true).show(EditorGlobals.stage);
                    }
                });
            }
        });
    }

    private void showToast(String message) {
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        EditorGlobals.ui.showStickyToast(message);
                    }
                });
            }
        });
    }

    public HotkeyBinding handleKeyDown(int keycode) {
        if (keycode == 0) {
            return null;
        }
        boolean isWelcomeShowing = EditorGlobals.ui.welcomeScreen.showing;
        int mode = EditorGlobals.editor.animateMode ? ActionContextFlags.ANIMATE : ActionContextFlags.SETUP;
        boolean isCtrl = EditorGlobals.isCtrlDown();
        boolean isShift = EditorGlobals.isShiftDown();
        boolean isAlt = EditorGlobals.isAltDown();
        for (HotkeyBinding binding : this.bindings) {
            if (binding.keyCode != keycode || binding.editorAction.context != ActionContextFlags.BOTH && binding.editorAction.context != mode || binding.ctrl != isCtrl || binding.shift != isShift || binding.alt != isAlt || isWelcomeShowing && !binding.editorAction.isGlobal || !isWelcomeShowing && EditorGlobals.ui.isDialogOpen() && !binding.editorAction.name.equals("Instant Tooltips")) continue;
            try {
                DiagnosticContext.addBreadcrumb("hotkey|" + binding.editorAction.name);
                if (binding.editorAction.execute()) {
                    EditorGlobals.ui.showHotkeyPopup(binding);
                    return binding;
                }
                DiagnosticContext.removeLastBreadcrumb();
            }
            catch (Throwable e) {
                throw new RuntimeException("Error during hotkey: " + binding, e);
            }
        }
        return null;
    }

    public boolean handleKeyTyped(char ch) {
        if (ch == '\u0000') {
            return false;
        }
        boolean isWelcomeShowing = EditorGlobals.ui.welcomeScreen.showing;
        int mode = EditorGlobals.editor.animateMode ? ActionContextFlags.ANIMATE : ActionContextFlags.SETUP;
        boolean isCtrl = EditorGlobals.isCtrlDown();
        boolean isShift = EditorGlobals.isShiftDown();
        boolean isAlt = EditorGlobals.isAltDown();
        for (HotkeyBinding binding : this.bindings) {
            if (binding.keyChar != ch || binding.editorAction.context != ActionContextFlags.BOTH && binding.editorAction.context != mode || binding.ctrl != isCtrl || binding.shift != isShift || binding.alt != isAlt || isWelcomeShowing && !binding.editorAction.isGlobal || !isWelcomeShowing && EditorGlobals.ui.isDialogOpen() && !binding.editorAction.name.equals("Instant Tooltips")) continue;
            try {
                DiagnosticContext.addBreadcrumb("hotkey|" + binding.editorAction.name);
                if (binding.editorAction.execute()) {
                    EditorGlobals.ui.showHotkeyPopup(binding);
                    return true;
                }
                DiagnosticContext.removeLastBreadcrumb();
            }
            catch (Throwable e) {
                throw new RuntimeException("Error during hotkey: " + binding, e);
            }
        }
        return false;
    }

    public EditorAction getAction(String actionName) {
        return this.editorActionRegistry.findAction(actionName);
    }

    public com.badlogic.gdx.utils.OrderedMap<String, EditorAction> getAllActions() {
        return this.editorActionRegistry.getAllActions();
    }

    public void executeAction(String actionName) {
        EditorAction action = this.getAction(actionName);
        if (action == null) {
            throw new RuntimeException("Hotkey action not found: " + action);
        }
        DiagnosticContext.addBreadcrumb("hotkey|" + action.name);
        action.execute();
    }

    public Array<HotkeyBinding> getBindings(String actionName) {
        EditorAction action = this.getAction(actionName);
        if (action == null) {
            throw new IllegalArgumentException("Hotkey action not found: " + actionName);
        }
        Array<HotkeyBinding> result = new Array<>();
        for (HotkeyBinding binding : this.bindings) {
            if (binding.editorAction != action) continue;
            result.add(binding);
        }
        return result;
    }

    public String getShortcut(String actionName) {
        EditorAction action = this.editorActionRegistry.findAction(actionName);
        for (HotkeyBinding binding : this.bindings) {
            if (binding.editorAction != action || binding.keyName == null) continue;
            return binding.toDisplayString(isMac);
        }
        return "";
    }

    public Array<String> getShortcuts(String actionName) {
        Array<String> shortcuts = new Array<>();
        EditorAction action = this.editorActionRegistry.findAction(actionName);
        for (HotkeyBinding binding : this.bindings) {
            if (binding.editorAction != action || binding.keyName == null) continue;
            shortcuts.add(binding.toDisplayString(isMac));
        }
        return shortcuts;
    }
}

