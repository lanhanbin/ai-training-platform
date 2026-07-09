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
public class ContainerService {

    private final ExperimentInstanceRepository instanceRepo;
    private final ExperimentActionRepository actionRepo;
    private final ExperimentRepository experimentRepo;
    private final ContainerTemplateRepository containerTemplateRepo;

    // ==================== Instance Lifecycle ====================

    @Transactional
    public InstanceVO startExperiment(Long experimentId, Long userId, InstanceStartReq req) {
        Experiment exp = experimentRepo.findById(experimentId)
                .orElseThrow(() -> new NoSuchElementException("实验不存在: " + experimentId));

        // 检查是否有未完成的旧实例
        Optional<ExperimentInstance> existing = instanceRepo
                .findByUserIdAndExperimentIdAndStatusIn(userId, experimentId,
                        List.of("NOT_STARTED", "RUNNING", "PAUSED"));
        if (existing.isPresent()) {
            return toInstanceVO(existing.get(), exp.getTitle());
        }

        // 检查重试次数
        if (exp.getMaxRetries() != null && exp.getMaxRetries() > 0) {
            int count = instanceRepo.countByUserAndExperiment(userId, experimentId);
            if (count >= exp.getMaxRetries()) {
                throw new IllegalStateException("已达到最大重试次数");
            }
        }

        // 创建实例
        ExperimentInstance instance = ExperimentInstance.builder()
                .experimentId(experimentId)
                .userId(userId)
                .courseId(req.getCourseId())
                .sectionId(req.getSectionId())
                .status("RUNNING")
                .currentParams(req.getParams() != null ? req.getParams() : exp.getDefaultParams())
                .startedAt(LocalDateTime.now())
                .build();

        // 模拟容器分配
        String containerId = "container-" + UUID.randomUUID().toString().substring(0, 8);
        instance.setContainerId(containerId);
        instance.setContainerIp("10.0.0." + (new Random().nextInt(200) + 1));
        instance.setContainerPort(8888 + new Random().nextInt(100));

        if (exp.getGpuRequired()) {
            instance.setGpuVendor("NVIDIA"); // 默认，实际应查询GPU池
            instance.setGpuNode("gpu-node-01");
        }

        instance = instanceRepo.save(instance);

        // 记录操作日志
        actionRepo.save(ExperimentAction.builder()
                .instanceId(instance.getId())
                .actionType("START").build());

        log.info("实验实例创建成功: experimentId={}, userId={}, containerId={}",
                experimentId, userId, containerId);
        return toInstanceVO(instance, exp.getTitle());
    }

    @Transactional
    public InstanceVO stopExperiment(Long instanceId, Long userId) {
        ExperimentInstance instance = instanceRepo.findById(instanceId)
                .orElseThrow(() -> new NoSuchElementException("实例不存在: " + instanceId));

        if (!instance.getUserId().equals(userId)) {
            throw new SecurityException("无权操作此实例");
        }

        instance.setStatus("COMPLETED");
        instance.setCompletedAt(LocalDateTime.now());
        if (instance.getStartedAt() != null) {
            instance.setTimeSpent((int)
                    java.time.Duration.between(instance.getStartedAt(), LocalDateTime.now()).getSeconds());
        }
        instanceRepo.save(instance);

        actionRepo.save(ExperimentAction.builder()
                .instanceId(instanceId).actionType("STOP").build());

        log.info("实验实例已停止: instanceId={}", instanceId);

        String title = experimentRepo.findById(instance.getExperimentId())
                .map(Experiment::getTitle).orElse("");
        return toInstanceVO(instance, title);
    }

    @Transactional
    public void pauseExperiment(Long instanceId, Long userId) {
        changeStatus(instanceId, userId, "PAUSED", "PAUSE");
    }

    @Transactional
    public InstanceVO resumeExperiment(Long instanceId, Long userId) {
        ExperimentInstance instance = instanceRepo.findById(instanceId)
                .orElseThrow(() -> new NoSuchElementException("实例不存在: " + instanceId));
        if (!instance.getUserId().equals(userId)) {
            throw new SecurityException("无权操作此实例");
        }
        instance.setStatus("RUNNING");
        instanceRepo.save(instance);
        actionRepo.save(ExperimentAction.builder()
                .instanceId(instanceId).actionType("RESUME").build());

        String title = experimentRepo.findById(instance.getExperimentId())
                .map(Experiment::getTitle).orElse("");
        return toInstanceVO(instance, title);
    }

    public InstanceVO getStatus(Long instanceId, Long userId) {
        ExperimentInstance instance = instanceRepo.findById(instanceId)
                .orElseThrow(() -> new NoSuchElementException("实例不存在: " + instanceId));
        if (!instance.getUserId().equals(userId)) {
            throw new SecurityException("无权查看此实例");
        }
        String title = experimentRepo.findById(instance.getExperimentId())
                .map(Experiment::getTitle).orElse("");
        return toInstanceVO(instance, title);
    }

    public List<InstanceVO> getMyInstances(Long userId, int page, int pageSize) {
        return instanceRepo.findByUserId(userId, PageRequest.of(page - 1, pageSize))
                .stream()
                .map(i -> {
                    String title = experimentRepo.findById(i.getExperimentId())
                            .map(Experiment::getTitle).orElse("");
                    return toInstanceVO(i, title);
                })
                .collect(Collectors.toList());
    }

    public List<InstanceVO> getMyCourseInstances(Long userId, Long courseId) {
        return instanceRepo.findByUserIdAndCourseId(userId, courseId).stream()
                .map(i -> {
                    String title = experimentRepo.findById(i.getExperimentId())
                            .map(Experiment::getTitle).orElse("");
                    return toInstanceVO(i, title);
                })
                .collect(Collectors.toList());
    }

    // ==================== Actions ====================

    @Transactional
    public void logAction(Long instanceId, Long userId, ActionLogReq req) {
        ExperimentInstance instance = instanceRepo.findById(instanceId)
                .orElseThrow(() -> new NoSuchElementException("实例不存在: " + instanceId));
        if (!instance.getUserId().equals(userId)) {
            throw new SecurityException("无权操作此实例");
        }
        actionRepo.save(ExperimentAction.builder()
                .instanceId(instanceId).actionType(req.getActionType())
                .actionData(req.getActionData()).build());
    }

    public List<ExperimentAction> getActions(Long instanceId) {
        return actionRepo.findByInstanceIdOrderByTimestampDesc(instanceId);
    }

    // ==================== Helpers ====================

    private void changeStatus(Long instanceId, Long userId, String status, String actionType) {
        ExperimentInstance instance = instanceRepo.findById(instanceId)
                .orElseThrow(() -> new NoSuchElementException("实例不存在: " + instanceId));
        if (!instance.getUserId().equals(userId)) {
            throw new SecurityException("无权操作此实例");
        }
        instance.setStatus(status);
        instanceRepo.save(instance);
        actionRepo.save(ExperimentAction.builder()
                .instanceId(instanceId).actionType(actionType).build());
    }

    private InstanceVO toInstanceVO(ExperimentInstance i, String experimentTitle) {
        return InstanceVO.builder()
                .id(i.getId()).experimentId(i.getExperimentId()).experimentTitle(experimentTitle)
                .userId(i.getUserId()).courseId(i.getCourseId()).sectionId(i.getSectionId())
                .status(i.getStatus()).containerId(i.getContainerId())
                .containerIp(i.getContainerIp()).containerPort(i.getContainerPort())
                .accessUrl(i.getContainerIp() != null && i.getContainerPort() != null
                        ? "http://" + i.getContainerIp() + ":" + i.getContainerPort() : null)
                .gpuNode(i.getGpuNode()).gpuVendor(i.getGpuVendor())
                .currentParams(i.getCurrentParams())
                .startedAt(i.getStartedAt()).completedAt(i.getCompletedAt())
                .timeSpent(i.getTimeSpent()).retryCount(i.getRetryCount())
                .score(i.getScore()).aiFeedback(i.getAiFeedback())
                .createdAt(i.getCreatedAt()).build();
    }
}
