package service;

import com.fasterxml.jackson.databind.ObjectMapper;
import model.WalletModel;
import model.WalletTransactionModel;
import util.ClientJsonUtil;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ClientWalletService {

    private final ApiClient api = ApiClient.getInstance();
    private final ObjectMapper mapper = new ObjectMapper();

    public WalletModel getWallet(String userId) throws Exception {
        String response = api.get("/wallet/" + userId);
        return ClientJsonUtil.fromJson(response, WalletModel.class);
    }

    public List<WalletTransactionModel> getTransactions(String userId) throws Exception {
        String response = api.get("/wallet/" + userId + "/transactions");
        return ClientJsonUtil.fromJsonList(response, WalletTransactionModel.class);
    }

    public void deposit(String userId, double amount) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userId", userId);
        body.put("amount", amount);

        api.post("/wallet/deposit", mapper.writeValueAsString(body));
    }
}