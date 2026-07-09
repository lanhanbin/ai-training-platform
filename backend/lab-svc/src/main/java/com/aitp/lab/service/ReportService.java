package com.aitp.lab.service;

import com.aitp.lab.dto.LabDTO.*;
import com.aitp.lab.entity.*;
import com.aitp.lab.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private final ExperimentReportRepository reportRepo;
    private final ExperimentInstanceRepository instanceRepo;
    private final ExperimentRepository experimentRepo;

    public ReportVO getByInstance(Long instanceId, Long userId) {
        ExperimentReport report = reportRepo.findByInstanceId(instanceId)
                .orElseThrow(() -> new NoSuchElementException("实验报告不存在"));
        return toVO(report);
    }

    @Transactional
    public ReportVO saveReport(Long instanceId, Long userId, ReportSaveReq req) {
        ExperimentInstance instance = instanceRepo.findById(instanceId)
                .orElseThrow(() -> new NoSuchElementException("实例不存在: " + instanceId));
        if (!instance.getUserId().equals(userId)) {
            throw new SecurityException("无权提交此报告");
        }

        ExperimentReport report = reportRepo.findByInstanceId(instanceId)
                .orElseGet(() -> ExperimentReport.builder()
                        .instanceId(instanceId)
                        .userId(userId)
                        .experimentId(instance.getExperimentId())
                        .build());

        report.setContent(req.getContent());
        if (req.getScreenshotUrls() != null) report.setScreenshotUrls(req.getScreenshotUrls());
        if (req.getAttachmentUrls() != null) report.setAttachmentUrls(req.getAttachmentUrls());
        report.setWordCount(req.getContent().length());
        report.setStatus("DRAFT");

        return toVO(reportRepo.save(report));
    }

    @Transactional
    public ReportVO submitReport(Long instanceId, Long userId) {
        ExperimentReport report = reportRepo.findByInstanceId(instanceId)
                .orElseThrow(() -> new NoSuchElementException("报告不存在，请先保存"));
        if (!report.getUserId().equals(userId)) {
            throw new SecurityException("无权操作此报告");
        }
        report.setStatus("SUBMITTED");
        report.setSubmittedAt(LocalDateTime.now());
        return toVO(reportRepo.save(report));
    }

    public List<ReportVO> getMyReports(Long userId) {
        return reportRepo.findByUserId(userId).stream()
                .map(this::toVO).collect(Collectors.toList());
    }

    public PageResult<ReportVO> getExperimentReports(Long experimentId, int page, int pageSize) {
        Page<ExperimentReport> result = reportRepo.findByExperimentId(
                experimentId, PageRequest.of(page - 1, pageSize));
        return PageResult.<ReportVO>builder()
                .items(result.getContent().stream().map(this::toVO).collect(Collectors.toList()))
                .total(result.getTotalElements()).page(page).pageSize(pageSize).build();
    }

    private ReportVO toVO(ExperimentReport r) {
        String title = experimentRepo.findById(r.getExperimentId())
                .map(Experiment::getTitle).orElse("");
        return ReportVO.builder()
                .id(r.getId()).instanceId(r.getInstanceId())
                .experimentId(r.getExperimentId()).experimentTitle(title)
                .userId(r.getUserId()).content(r.getContent())
                .screenshotUrls(r.getScreenshotUrls()).attachmentUrls(r.getAttachmentUrls())
                .wordCount(r.getWordCount()).status(r.getStatus())
                .submittedAt(r.getSubmittedAt()).createdAt(r.getCreatedAt()).build();
    }
}
