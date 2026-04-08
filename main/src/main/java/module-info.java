module javafx.langchain4j.rag.adv.alt {
    requires javafx.controls;
    requires javafx.graphics;
    requires javafx.base;
    requires javafx.fxml;
    requires langchain4j;
    requires langchain4j.core;
    requires langchain4j.open.ai;
    requires com.opencsv;
    requires org.apache.pdfbox;

    opens assignment.ragadv to javafx.fxml;
    exports assignment.ragadv;
}