package com.curvelance;

import com.curvelance.model.NlpRuleBasedIntendRecognition;

public class Main {
    public static void main(String[] args) {
        NlpRuleBasedIntendRecognition.init();
        NlpRuleBasedIntendRecognition.findIntent("I want a vegetarian pizza.");
    }
}