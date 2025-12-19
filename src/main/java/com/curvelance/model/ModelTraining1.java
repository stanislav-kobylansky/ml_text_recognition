package com.curvelance.model;

import edu.stanford.nlp.classify.Classifier;
import edu.stanford.nlp.classify.ColumnDataClassifier;
import edu.stanford.nlp.classify.GeneralDataset;
import edu.stanford.nlp.ling.Datum;

import java.io.FileReader;
import java.util.Properties;

public class ModelTraining1 {
    public static void main(String[] args) throws Exception {
        Properties props = new Properties();
        props.load(new FileReader("src/main/resources/model/intent.prop"));
        System.out.println("Loaded properties:");
        props.forEach((k,v) -> System.out.println(k + " = " + v));

        ColumnDataClassifier cdc = new ColumnDataClassifier(props);
        GeneralDataset<String, String> data = cdc.readTrainingExamples("src/main/resources/model/data.txt");

        Classifier<String, String> cl = cdc.makeClassifier(data);
        Datum<String,String> datum = cdc.makeDatumFromLine("unknown\twhats your hometown".toLowerCase());
        System.out.println("Predicted intent: " + cl.classOf(datum));
    }
}
