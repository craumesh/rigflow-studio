package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import java.util.Comparator;

public final class ModelComparator {
    public static final Comparator<NamedItem> nameComparator = new Comparator<NamedItem>() {
        @Override
        public int compare(NamedItem first, NamedItem second) {
            return first.getItemName().compareTo(second.getItemName());
        }
    };
    public static final Comparator<NamedItem> naturalNameComparator = new Comparator<NamedItem>() {
        @Override
        public int compare(NamedItem first, NamedItem second) {
            return ModelComparator.naturalComparator.compare(first.getItemName(), second.getItemName());
        }
    };
    public static final NaturalStringComparator naturalComparator = new NaturalStringComparator();
    public static Comparator<SlotModel> slotOrderComparator = new Comparator<SlotModel>() {
        @Override
        public int compare(SlotModel first, SlotModel second) {
            if (first.skeleton != second.skeleton) {
                return first.skeleton.name.compareTo(second.skeleton.name);
            }
            int firstIndex = first.skeleton.getActiveDrawOrder().indexOf(first, true);
            int secondIndex = second.skeleton.getActiveDrawOrder().indexOf(second, true);
            return firstIndex - secondIndex;
        }
    };
    private static final Array<BoneModel> tempBones = new Array<>(false, 32);
    public static Comparator<TimelineModel> timelineComparator = new Comparator<TimelineModel>() {
        private int getTimelineOrder(Class<?> timelineClass) {
            if (timelineClass == RotateTimeline.class) {
                return 0;
            }
            if (timelineClass == TranslateTimeline.class) {
                return 1;
            }
            if (timelineClass == ScaleTimeline.class) {
                return 2;
            }
            if (timelineClass == ShearTimeline.class) {
                return 3;
            }
            if (timelineClass == TwoColorTimeline.class) {
                return 4;
            }
            if (timelineClass == AttachmentTimeline.class) {
                return 5;
            }
            if (timelineClass == DeformTimeline.class) {
                return 6;
            }
            if (timelineClass == IkConstraintTimeline.class) {
                return 7;
            }
            if (timelineClass == TransformConstraintTimeline.class) {
                return 8;
            }
            if (timelineClass == PathConstraintPositionTimeline.class) {
                return 9;
            }
            if (timelineClass == PathConstraintSpacingTimeline.class) {
                return 10;
            }
            if (timelineClass == PathConstraintMixTimeline.class) {
                return 11;
            }
            if (timelineClass == EventTimeline.class) {
                return 12;
            }
            if (timelineClass == DrawOrderTimeline.class) {
                return 13;
            }
            throw new RuntimeException();
        }

        @Override
        public int compare(TimelineModel first, TimelineModel second) {
            int result = this.getTimelineOrder(first.timelineClass) - this.getTimelineOrder(second.timelineClass);
            if (result != 0) {
                return result;
            }
            if (first.timelineClass == EventTimeline.class) {
                return first.event.name.compareTo(second.event.name);
            }
            if (first.timelineClass == TwoColorTimeline.class || first.timelineClass == AttachmentTimeline.class || first.timelineClass == DeformTimeline.class) {
                result = first.slot.name.compareTo(second.slot.name);
                if (result != 0) {
                    return result;
                }
                result = this.getTimelineOrder(first.timelineClass) - this.getTimelineOrder(second.timelineClass);
            }
            return result;
        }
    };
    public static Comparator<AnimationKey> keyTimeComparator = new Comparator<AnimationKey>() {
        @Override
        public int compare(AnimationKey first, AnimationKey second) {
            float delta = first.time - second.time;
            if (delta == 0.0f) {
                return 0;
            }
            return delta > 0.0f ? 1 : -1;
        }
    };

    public static void sortBonesParentFirst(Array<BoneModel> bones) {
        Array<BoneModel> remaining = tempBones;
        remaining.addAll(bones, 1, bones.size - 1);
        bones.truncate(1);
        bones.first().sortVisited = true;
        int count = remaining.size;
        int index;
        for (index = 0; index < count; ++index) {
            remaining.get(index).sortVisited = false;
        }
        count = remaining.size;
        for (index = 0; index < count; ++index) {
            BoneModel bone = remaining.get(index);
            if (bone.sortVisited) continue;
            ModelComparator.addWithParents(bone, bones);
        }
        remaining.clear();
    }

    private static void addWithParents(BoneModel bone, Array<BoneModel> bones) {
        if (bone.parent != null && !bone.parent.sortVisited) {
            ModelComparator.addWithParents(bone.parent, bones);
            if (bone.sortVisited) {
                return;
            }
        }
        bone.sortVisited = true;
        bones.add(bone);
    }

    public static final class NaturalStringComparator implements Comparator<String> {
        @Override
        public int compare(String first, String second) {
            int firstIndex = 0;
            int secondIndex = 0;
            while (true) {
                int firstZeros = 0;
                int secondZeros = 0;
                char firstChar = NaturalStringComparator.charAtOrZero(first, firstIndex);
                char secondChar = NaturalStringComparator.charAtOrZero(second, secondIndex);
                while (Character.isSpaceChar(firstChar) || firstChar == '0') {
                    firstZeros = firstChar == '0' ? firstZeros + 1 : 0;
                    firstChar = NaturalStringComparator.charAtOrZero(first, ++firstIndex);
                }
                while (Character.isSpaceChar(secondChar) || secondChar == '0') {
                    secondZeros = secondChar == '0' ? secondZeros + 1 : 0;
                    secondChar = NaturalStringComparator.charAtOrZero(second, ++secondIndex);
                }
                if (Character.isDigit(firstChar) && Character.isDigit(secondChar)) {
                    int result = NaturalStringComparator.compareRight(first, firstIndex, second, secondIndex);
                    if (result != 0) {
                        return result;
                    }
                }
                if (firstChar < secondChar) {
                    return -1;
                }
                if (firstChar > secondChar) {
                    return 1;
                }
                if (firstChar == '\u0000' && secondChar == '\u0000') {
                    return first.compareTo(second);
                }
                ++firstIndex;
                ++secondIndex;
            }
        }

        private static int compareRight(String first, int firstIndex, String second, int secondIndex) {
            int bias = 0;
            while (true) {
                char firstChar = NaturalStringComparator.charAtOrZero(first, firstIndex);
                char secondChar = NaturalStringComparator.charAtOrZero(second, secondIndex);
                if (!Character.isDigit(firstChar) && !Character.isDigit(secondChar)) {
                    return bias;
                }
                if (!Character.isDigit(firstChar)) {
                    return -1;
                }
                if (!Character.isDigit(secondChar)) {
                    return 1;
                }
                if (firstChar == '\u0000' && secondChar == '\u0000') {
                    return bias;
                }
                if (bias == 0) {
                    if (firstChar < secondChar) {
                        bias = -1;
                    } else if (firstChar > secondChar) {
                        bias = 1;
                    }
                }
                ++firstIndex;
                ++secondIndex;
            }
        }

        private static char charAtOrZero(String text, int index) {
            return index >= text.length() ? '\u0000' : text.charAt(index);
        }
    }
}
