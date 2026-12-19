package com.ownProject.rigflow.editor.files;

import java.util.Comparator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NaturalFileComparator implements Comparator<FileProcessorEntry> {
    private Pattern pattern = Pattern.compile("(.*?)(\\d+)$");

    @Override
    public int compare(FileProcessorEntry first, FileProcessorEntry second) {
        String firstName = first.inputFile.getName();
        int dotIndex = firstName.lastIndexOf('.');
        if (dotIndex != -1) {
            firstName = firstName.substring(0, dotIndex);
        }
        String secondName = second.inputFile.getName();
        dotIndex = secondName.lastIndexOf('.');
        if (dotIndex != -1) {
            secondName = secondName.substring(0, dotIndex);
        }
        String firstBase = firstName;
        String secondBase = secondName;
        int firstNumber = 0;
        int secondNumber = 0;
        Matcher firstMatcher = this.pattern.matcher(firstName);
        if (firstMatcher.matches()) {
            try {
                firstNumber = Integer.parseInt(firstMatcher.group(2));
                firstBase = firstMatcher.group(1);
            }
            catch (Exception ignored) {
                // the digits do not fit an int: compare by the plain name
            }
        }
        Matcher secondMatcher = this.pattern.matcher(secondName);
        if (secondMatcher.matches()) {
            try {
                secondNumber = Integer.parseInt(secondMatcher.group(2));
                secondBase = secondMatcher.group(1);
            }
            catch (Exception ignored) {
                // the digits do not fit an int: compare by the plain name
            }
        }
        int result = firstBase.compareTo(secondBase);
        if (result != 0 || firstNumber == secondNumber) {
            return result;
        }
        return firstNumber - secondNumber;
    }
}

