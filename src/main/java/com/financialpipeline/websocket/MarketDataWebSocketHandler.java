package com.financialpipeline.websocket;

import com.financialpipeline.model.MarketData;
import com.financialpipeline.service.MarketDataStreamingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket handler for real-time market data streaming.
 * Handles client connections and pushes live updates.
 */
@Slf4j
@Component
public class MarketDataWebSocketHandler extends TextWebSocketHandler {
    private final MarketDataStreamingService streamingService;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, WebSocketSession> activeSessions;
    private final ConcurrentHashMap<String, Set<String>> sessionSubscriptions;

    public MarketDataWebSocketHandler(MarketDataStreamingService streamingService) {
        this.streamingService = streamingService;
        this.objectMapper = new ObjectMapper();
        this.activeSessions = new ConcurrentHashMap<>();
        this.sessionSubscriptions = new ConcurrentHashMap<>();
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        activeSessions.put(session.getId(), session);
        sessionSubscriptions.put(session.getId(), ConcurrentHashMap.newKeySet());
        
        log.info("WebSocket connection established: {}", session.getId());
        
        Map<String, Object> welcomeMessage = new HashMap<>();
        welcomeMessage.put("type", "CONNECTED");
        welcomeMessage.put("message", "Connected to Financial Data Pipeline");
        welcomeMessage.put("session_id", session.getId());
        
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(welcomeMessage)));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        try {
            Map<String, Object> request = objectMapper.readValue(message.getPayload(), Map.class);
            String action = (String) request.get("action");

            if ("SUBSCRIBE".equals(action)) {
                handleSubscribe(session, request);
            } else if ("UNSUBSCRIBE".equals(action)) {
                handleUnsubscribe(session, request);
            } else if ("GET_MARKET_DATA".equals(action)) {
                handleGetMarketData(session, request);
            } else if ("GET_ALL_DATA".equals(action)) {
                handleGetAllData(session);
            } else {
                sendError(session, "Unknown action: " + action);
            }
        } catch (Exception e) {
            log.error("Error handling WebSocket message", e);
            sendError(session, "Error processing request: " + e.getMessage());
        }
    }

    /**
     * Handle subscription request
     */
    private void handleSubscribe(WebSocketSession session, Map<String, Object> request) throws Exception {
        String ticker = (String) request.get("ticker");
        
        if (ticker == null || ticker.trim().isEmpty()) {
            sendError(session, "Ticker is required");
            return;
        }

        Set<String> subscriptions = sessionSubscriptions.get(session.getId());
        subscriptions.add(ticker);

        // Create listener for this subscription
        MarketDataStreamingService.MarketDataListener listener = marketData -> {
            try {
                Map<String, Object> updateMessage = new HashMap<>();
                updateMessage.put("type", "MARKET_UPDATE");
                updateMessage.put("ticker", ticker);
                updateMessage.put("data", marketData);
                updateMessage.put("timestamp", System.currentTimeMillis());
                
                session.sendMessage(new TextMessage(objectMapper.writeValueAsString(updateMessage)));
            } catch (Exception e) {
                log.error("Error sending market update", e);
            }
        };

        streamingService.subscribeToTicker(ticker, listener);

        // Send subscription confirmation
        Map<String, Object> confirmMessage = new HashMap<>();
        confirmMessage.put("type", "SUBSCRIBED");
        confirmMessage.put("ticker", ticker);
        confirmMessage.put("message", "Successfully subscribed to " + ticker);
        
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(confirmMessage)));
        log.debug("Client subscribed to ticker: {}", ticker);
    }

    /**
     * Handle unsubscription request
     */
    private void handleUnsubscribe(WebSocketSession session, Map<String, Object> request) throws Exception {
        String ticker = (String) request.get("ticker");
        
        if (ticker == null || ticker.trim().isEmpty()) {
            sendError(session, "Ticker is required");
            return;
        }

        Set<String> subscriptions = sessionSubscriptions.get(session.getId());
        subscriptions.remove(ticker);

        Map<String, Object> confirmMessage = new HashMap<>();
        confirmMessage.put("type", "UNSUBSCRIBED");
        confirmMessage.put("ticker", ticker);
        
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(confirmMessage)));
        log.debug("Client unsubscribed from ticker: {}", ticker);
    }

    /**
     * Handle get market data request
     */
    private void handleGetMarketData(WebSocketSession session, Map<String, Object> request) throws Exception {
        String ticker = (String) request.get("ticker");
        
        if (ticker == null || ticker.trim().isEmpty()) {
            sendError(session, "Ticker is required");
            return;
        }

        MarketData marketData = streamingService.getLatestMarketData(ticker);
        
        if (marketData == null) {
            sendError(session, "No data available for ticker: " + ticker);
            return;
        }

        Map<String, Object> responseMessage = new HashMap<>();
        responseMessage.put("type", "MARKET_DATA");
        responseMessage.put("ticker", ticker);
        responseMessage.put("data", marketData);
        responseMessage.put("timestamp", System.currentTimeMillis());
        
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(responseMessage)));
    }

    /**
     * Handle get all market data request
     */
    private void handleGetAllData(WebSocketSession session) throws Exception {
        Map<String, MarketData> allData = streamingService.getAllMarketData();
        
        Map<String, Object> responseMessage = new HashMap<>();
        responseMessage.put("type", "ALL_MARKET_DATA");
        responseMessage.put("count", allData.size());
        responseMessage.put("data", allData);
        responseMessage.put("timestamp", System.currentTimeMillis());
        
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(responseMessage)));
    }

    /**
     * Send error message to client
     */
    private void sendError(WebSocketSession session, String errorMessage) throws Exception {
        Map<String, Object> errorMsg = new HashMap<>();
        errorMsg.put("type", "ERROR");
        errorMsg.put("message", errorMessage);
        errorMsg.put("timestamp", System.currentTimeMillis());
        
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(errorMsg)));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        activeSessions.remove(session.getId());
        sessionSubscriptions.remove(session.getId());
        log.info("WebSocket connection closed: {}", session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        log.error("WebSocket transport error for session: {}", session.getId(), exception);
    }

    /**
     * Broadcast market data update to all subscribed clients
     */
    public void broadcastMarketUpdate(String ticker, MarketData marketData) {
        Map<String, Object> updateMessage = new HashMap<>();
        updateMessage.put("type", "MARKET_UPDATE");
        updateMessage.put("ticker", ticker);
        updateMessage.put("data", marketData);
        updateMessage.put("timestamp", System.currentTimeMillis());

        try {
            String payload = objectMapper.writeValueAsString(updateMessage);
            for (Map.Entry<String, WebSocketSession> entry : activeSessions.entrySet()) {
                Set<String> subscriptions = sessionSubscriptions.get(entry.getKey());
                if (subscriptions != null && subscriptions.contains(ticker)) {
                    entry.getValue().sendMessage(new TextMessage(payload));
                }
            }
        } catch (Exception e) {
            log.error("Error broadcasting market update", e);
        }
    }
}
