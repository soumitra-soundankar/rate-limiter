package com.nft.rate_limiter.request;

public class Request {

    private final String requestId;

    private final String userId;

    private final String userName;

    private final String context;

    public Request(String context) {
        this.requestId = null;
        this.userId = null;
        this.userName = null;
        this.context = context;
    }
    public Request(String requestId, String userId, String userName, String context) {
        this.requestId = requestId;
        this.userId = userId;
        this.userName = userName;
        this.context = context;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getUserId() {
        return userId;
    }

    public String getUserName() {
        return userName;
    }

    public String getContext() {
        return context;
    }
}
