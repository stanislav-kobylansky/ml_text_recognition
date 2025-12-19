package com.curvelance.model;

import com.curvelance.InputUtils;
import edu.stanford.nlp.classify.Classifier;
import edu.stanford.nlp.classify.ColumnDataClassifier;
import edu.stanford.nlp.classify.Dataset;
import edu.stanford.nlp.classify.GeneralDataset;
import edu.stanford.nlp.ling.BasicDatum;
import edu.stanford.nlp.ling.Datum;
import edu.stanford.nlp.stats.Counter;
import edu.stanford.nlp.util.Generics;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import static java.util.Comparator.comparingDouble;
import static java.util.stream.Collectors.joining;

public class IntentModelTrainer {
    record Feature(long id, String value) { }
    record Features(String sentence, List<Feature> featureList) { }
    record Intent(String label, List<Features> features) { }

    public static void main(String[] args) throws Exception {
        Map<String, Feature> knownFeatures = new HashMap<>();
        Map<String, Map<String, Intent>> trainingData = new HashMap<>();
        InputUtils.readJsonArrayKv("/model/CLINC150.json", "oos_val", (domain, sentence, label) -> {
            trainingData.computeIfAbsent(domain, __ -> new HashMap<>())
                    .computeIfAbsent(label, _ -> new Intent(label, new ArrayList<>()))
                    .features.add(toFeatures(sentence, knownFeatures));
        });

        trainingData.entrySet().stream()
                .map(entry -> entry.getKey() + ": " + entry.getValue().size())
                .forEach(System.out::println);

        Collection<Intent> trainData = trainingData.get("train").values();
        Collection<Intent> testData = trainingData.get("test").values();

        saveTrainingData(trainData, "src/main/resources/model/data.svm");
        saveHumanReadableTrainingData(trainData, knownFeatures, "src/main/resources/model/data.txt");
        saveVocab(knownFeatures, "src/main/resources/model/vocab.txt");

        Properties props = new Properties();
        props.load(new FileReader("src/main/resources/model/intent.prop"));
        System.out.println("Loaded properties:");
        props.forEach((k,v) -> System.out.println(k + " = " + v));

        ColumnDataClassifier cdc = new ColumnDataClassifier(props);
        //GeneralDataset<String, String> data = cdc.readTrainingExamples("src/main/resources/model/data.txt");
        GeneralDataset<String, String> data = trainingDataset(trainData);

        Datum<String, String> datum0 = data.getDatum(0);
        System.out.println("Datum: " + datum0);
        System.out.println("Total feature count: " + data.featureIndex.size());

        Classifier<String, String> cl = cdc.makeClassifier(data);
        Datum<String,String> datum = cdc.makeDatumFromLine("unknown\twhats your hometown".toLowerCase());
        System.out.println("Predicted intent: " + cl.classOf(datum));
        Counter<String> scores = cl.scoresOf(datum);
        List<Map.Entry<String, Double>> sortedScores = scores.entrySet().stream()
                        .sorted(comparingDouble(Map.Entry::getValue)).toList().reversed();
        String scoresStr = sortedScores.stream()
                .map(entry -> entry.getKey() + ": " + entry.getValue())
                .collect(joining(", "));
        System.out.println("Scores: " + scoresStr);

        testModel(cl, cdc, testData);

//        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream("src/main/resources/model/intent_model.ser.gz"))) {
//            oos.writeObject(cl);
//        }
//        Classifier<String, String> classifier;
//        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream("src/main/resources/model/intent_model.ser.gz"))) {
//            classifier = (Classifier<String, String>) ois.readObject();
//        }
    }

    private static GeneralDataset<String, String> trainingDataset(Collection<Intent> trainData) {
        GeneralDataset<String, String> dataset = new Dataset<>();
        for(Intent intent: trainData) {
            String label = intent.label;
            for(Features features: intent.features) {
                List<String> strFeatures = new ArrayList<>();
                strFeatures.add("CLASS");
                for (Feature feature: features.featureList()) {
                    if (SKIP_WORDS.contains(feature.value)) {
                        continue;
                    }
                    strFeatures.add("1-SW-" + feature.value);
                }
                Datum<String, String> datum = new BasicDatum<>(strFeatures, label);
                dataset.add(datum);
            }
        }

        return dataset;
    }

    private static void testModel(Classifier<String, String> cl, ColumnDataClassifier cdc, Collection<Intent> testData) {
        long validPrediction = 0;
        long invalidPrediction = 0;
        for(Intent intent: testData) {
            for(Features features: intent.features) {
                String sentence = features.sentence;
                Datum<String,String> datum = cdc.makeDatumFromLine("unknown\t"+sentence);
                String predictedLabel = cl.classOf(datum);
                if (predictedLabel.equals(intent.label)) {
                    ++validPrediction;
                } else {
                    ++invalidPrediction;
                    System.out.println("Expected: " + intent.label + ", got: " + predictedLabel + ", sentence: " + sentence);
                }
            }
        }

        System.out.println("validPredictions: " + validPrediction + ", invalidPrediction " + invalidPrediction);
        System.out.println("Correctness: " + (100*validPrediction)/(validPrediction + invalidPrediction));
    }

    private static String stringBuildQuery(String input, Map<String, Feature> features) {
        List<String> words = toWords(input);
        StringBuilder featureStr = new StringBuilder();
        for(String word: words) {
            Feature feature = features.get(word);
            if (feature != null) {
                featureStr.append(feature.id).append(":1 ");
            }
        }
        return "unknown_intent " + featureStr.toString().trim() + "#";
    }

    private static void saveHumanReadableTrainingData(Collection<Intent> trainData, Map<String, Feature> knownFeatures, String filePath) throws Exception {
        try (Writer svmWriter = new FileWriter(filePath)) {
            trainData.forEach(intent -> intent.features.forEach(features -> {
                String line = intent.label + "\t" + features.featureList.stream().map(feature -> feature.value).collect(joining(" ")) + "\n";
                try {
                    svmWriter.write(line);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }));
        }
    }

    private static void saveTrainingData(Collection<Intent> trainData, String filePath) throws Exception {
        try (SvmLightWriter svmWriter = new SvmLightWriter(filePath)) {
            trainData.forEach(intent -> intent.features.forEach(features -> svmWriter.write(
                    intent.label,
                    features.featureList.stream().map(feature -> feature.id + "").toList()
            )));
        }
    }

    private static void saveVocab(Map<String, Feature> knownFeatures, String vocabFile) throws IOException {
        try (OutputStream out = new FileOutputStream(vocabFile)) {
            for(Feature feature: knownFeatures.values()) {
                String line = feature.id + " " + feature.value + "\n";
                out.write(line.getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    private static Features toFeatures(String sentence, Map<String, Feature> knownFeatures) {
        List<Feature> result = new ArrayList<>();

        List<String> words = toWords(sentence);
        for(String word: words) {
            Feature feature;
            if (knownFeatures.containsKey(word)) {
                feature = knownFeatures.get(word);
            } else {
                feature = new Feature(knownFeatures.size()+1, word);
                knownFeatures.put(feature.value, feature);
            }
            result.add(feature);
        }

        return new Features(sentence, result);
    }

    private static Set<String> SKIP_WORDS = Set.of(
            "a", "an", "the", "to", "me", "my", "for", "and", "of",
            "on", "in", "is", "it", "at", "that", "this", "with", "please", "are"
    );
    private static List<String> toWords(String sentence) {
        return Arrays.stream(sentence.split(" "))
                .map(IntentModelTrainer::trimWord)
                .filter(word -> !word.isEmpty() && !SKIP_WORDS.contains(word))
                .toList();
    }


    private static String trimWord(String word) {
        word = word.trim().toLowerCase();
        StringBuilder result = new StringBuilder();
        for(int i = 0; i != word.length(); ++i) {
            char ch = word.charAt(i);
            if (!Character.isLetterOrDigit(ch)) {
                continue;
            }
            result.append(ch);
        }
        return result.toString();
    }
}
