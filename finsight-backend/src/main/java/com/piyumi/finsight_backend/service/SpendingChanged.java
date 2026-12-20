package com.piyumi.finsight_backend.service;

/** Published when a user's transactions were added or edited. */
public record SpendingChanged(String email) {}
