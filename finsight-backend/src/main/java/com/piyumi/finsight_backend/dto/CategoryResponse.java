package com.piyumi.finsight_backend.dto;

import com.piyumi.finsight_backend.entity.Transaction;

public record CategoryResponse(Long id, String name, Transaction.Type type, String icon) {}
