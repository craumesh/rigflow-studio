package com.ownProject.rigflow.editor.utils;

import com.ownProject.rigflow.test.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies recent favorites preservation: a list of recent paths that is full (max 50) cuts the oldest entries off when a new
 * path is put first, and the oldest entry is a favorite as soon as the user keeps one for long: favorites are lost with the rest.
 * <p>
 * RecentPaths.prependPath is called directly (it is private): recordRecentPath does nothing in the headless editor and asks for the
 * main thread. Nothing here reads user.home: prependPath only uses the list and the clock.
 * <ul>
 * <li>a favorite and 60 other paths put first, one after the other, in a list with max 50: the favorite is still there and the list
 * has 51 entries (the size rule stays: the list is cut to max, then the new path is put first);</li>
 * <li>3 favorites and 60 other paths: all 3 favorites are there, again 51 entries;</li>
 * <li>control, not changed by the fix: the list of a project (RecentPaths(1), made in recordRecentPath) with 3 paths has 2 entries.</li>
 * </ul>
 */
public class RecentFavoritesTest {
    private static RecentPath prepend(RecentPaths list, String path) throws Exception {
        Method method = RecentPaths.class.getDeclaredMethod("prependPath", String.class, int.class);
        method.setAccessible(true);
        try {
            return (RecentPath)method.invoke(list, path, -1);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception) throw (Exception)e.getCause();
            throw e;
        }
    }

    private static RecentPaths listWithMax(int max) throws Exception {
        Constructor<RecentPaths> constructor = RecentPaths.class.getDeclaredConstructor(int.class);
        constructor.setAccessible(true);
        return constructor.newInstance(max);
    }

    private static List<String> favoritesOf(RecentPaths list) {
        List<String> favorites = new ArrayList<>();
        for (RecentPath path : list.paths) if (path.favorite) favorites.add(path.path);
        return favorites;
    }

    private static void putFavorites(RecentPaths list, int count) throws Exception {
        for (int i = 0; i < count; i++) prepend(list, "D:/favorite/f" + i + ".rigflow").favorite = true;
    }

    private static void putOthers(RecentPaths list, int count) throws Exception {
        for (int i = 0; i < count; i++) prepend(list, "D:/work/p" + i + ".rigflow");
    }

    @Test(timeout = 60000)
    public void oneFavoriteSurvivesSixtyNewerPaths() throws Exception {
        RecentPaths list = new RecentPaths();
        assertEquals("max of the preferences list", 50, list.max);
        putFavorites(list, 1);
        putOthers(list, 60);
        assertEquals("favorites in the list after 60 newer paths", "[D:/favorite/f0.rigflow]", favoritesOf(list).toString());
        assertEquals("entries in the list", 51, list.paths.size);
    }

    @Test(timeout = 60000)
    public void threeFavoritesSurviveSixtyNewerPaths() throws Exception {
        RecentPaths list = new RecentPaths();
        putFavorites(list, 3);
        putOthers(list, 60);
        List<String> favorites = favoritesOf(list);
        java.util.Collections.sort(favorites);
        assertEquals("favorites in the list after 60 newer paths", "[D:/favorite/f0.rigflow, D:/favorite/f1.rigflow, D:/favorite/f2.rigflow]", favorites.toString());
        assertEquals("entries in the list", 51, list.paths.size);
    }

    /** Control: the list of a project keeps its size rule (max 1, so 2 entries after the second path). */
    @Test(timeout = 60000)
    public void projectListWithMaxOneHasTwoEntriesAfterThreePaths() throws Exception {
        RecentPaths list = listWithMax(1);
        for (int i = 0; i < 3; i++) prepend(list, "D:/work/project" + i + "/image.png");
        assertEquals("entries in the list with max 1 after 3 paths", 2, list.paths.size);
        assertEquals("newest path first", "D:/work/project2/image.png", list.paths.first().path);
    }
}
