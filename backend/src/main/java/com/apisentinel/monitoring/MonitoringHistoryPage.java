package com.apisentinel.monitoring;

import java.util.List;
public record MonitoringHistoryPage(List<MonitoringResultResponse> content, int page, int size,
        long totalElements, int totalPages, boolean first, boolean last) { }
