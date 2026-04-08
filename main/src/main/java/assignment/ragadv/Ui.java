package assignment.ragadv;

import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

public class Ui {
    public static TableView<RetrievalHit> buildHitsTable() {
        TableView<RetrievalHit> tableView = new TableView<>();

        TableColumn<RetrievalHit, String> src = new TableColumn<>("Source");
        src.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().source()));

        TableColumn<RetrievalHit, String> path = new TableColumn<>("Path");
        path.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().path()));

        TableColumn<RetrievalHit, String> snippet = new TableColumn<>("Snippet");
        snippet.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().snippet()));

        TableColumn<RetrievalHit, Number> score = new TableColumn<>("Score");
        score.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().score()));

        tableView.getColumns().addAll(src, path, snippet, score);
        tableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        return tableView;
    }
}
