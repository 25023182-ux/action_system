package controller;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import model.AuctionModel;
import model.UserModel;
import service.ApiClient;
import service.ClientAuctionService;
import util.AlertUtil;

public class ClientAdminController {

    // â”€â”€ Users tab â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    @FXML private TableView<UserModel>            usersTable;
    @FXML private TableColumn<UserModel, String>  colUsername;
    @FXML private TableColumn<UserModel, String>  colEmail;
    @FXML private TableColumn<UserModel, String>  colRole;

    // â”€â”€ Auctions tab â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    @FXML private TableView<AuctionModel>           auctionsTable;
    @FXML private TableColumn<AuctionModel, String> colItem;
    @FXML private TableColumn<AuctionModel, String> colStatus;
    @FXML private TableColumn<AuctionModel, Double> colPrice;

    private final ObservableList<UserModel>    users    = FXCollections.observableArrayList();
    private final ObservableList<AuctionModel> auctions = FXCollections.observableArrayList();
    private final ClientAuctionService clientAuctionService = new ClientAuctionService();

    @FXML
    public void initialize() {
        colUsername.setCellValueFactory(new PropertyValueFactory<>("username"));
        colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
        colRole.setCellValueFactory(new PropertyValueFactory<>("role"));
        usersTable.setItems(users);

        colItem.setCellValueFactory(new PropertyValueFactory<>("itemName"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        colPrice.setCellValueFactory(new PropertyValueFactory<>("currentPrice"));
        auctionsTable.setItems(auctions);

        loadData();
    }

    private void loadData() {
        try {
            users.setAll(ApiClient.getInstance().getAllUsers());
            auctions.setAll(clientAuctionService.getAllAuctions());
        } catch (Exception e) {
            AlertUtil.showError("Load Error", e.getMessage());
        }
    }

    @FXML
    private void handleDeleteUser() {
        UserModel selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) { AlertUtil.showWarning("Select a user."); return; }
        try {
            ApiClient.getInstance().deleteUser(selected.getId());
            AlertUtil.showSuccess("User deleted.");
            loadData();
        } catch (Exception e) {
            AlertUtil.showError("Delete Error", e.getMessage());
        }
    }

    @FXML
    private void handleCancelAuction() {
        AuctionModel selected = auctionsTable.getSelectionModel().getSelectedItem();
        if (selected == null) { AlertUtil.showWarning("Select an auction."); return; }
        try {
            clientAuctionService.cancelAuction(selected.getId());
            AlertUtil.showSuccess("Auction cancelled.");
            loadData();
        } catch (Exception e) {
            AlertUtil.showError("Cancel Error", e.getMessage());
        }
    }

    @FXML
    private void handleRefresh() { loadData(); }
}
