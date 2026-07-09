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

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExperimentService {

    private final ExperimentRepository experimentRepo;
    private final ExperimentParamRepository paramRepo;
    private final EvalRuleRepository evalRuleRepo;
    private final ReportTemplateRepository reportTemplateRepo;
    private final SectionExperimentRepository sectionExperimentRepo;

    // ==================== Experiment CRUD ====================

    public PageResult<ExperimentVO> search(String keyword, String module, String labType,
                                           String difficulty, int page, int pageSize) {
        Page<Experiment> result = experimentRepo.search(
                keyword, module, labType, difficulty, PageRequest.of(page - 1, pageSize));

        List<ExperimentVO> items = result.getContent().stream()
                .map(this::toVO)
                .collect(Collectors.toList());

        return PageResult.<ExperimentVO>builder()
                .items(items).total(result.getTotalElements())
                .page(page).pageSize(pageSize).build();
    }

    public List<ExperimentVO> findBySection(Long sectionId) {
        return experimentRepo.findBySectionId(sectionId).stream()
                .map(this::toVO).collect(Collectors.toList());
    }

    public ExperimentVO getDetail(Long id) {
        Experiment exp = experimentRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("实验不存在: " + id));
        return toVO(exp);
    }

    @Transactional
    public ExperimentVO create(ExperimentCreateReq req) {
        Experiment exp = Experiment.builder()
                .title(req.getTitle())
                .description(req.getDescription())
                .module(req.getModule())
                .labType(req.getLabType())
                .difficulty(req.getDifficulty())
                .estimatedMinutes(req.getEstimatedMinutes())
                .experimentImage(req.getExperimentImage())
                .guideContent(req.getGuideContent())
                .defaultParams(req.getDefaultParams() != null ? req.getDefaultParams() : Map.of())
                .gpuRequired(req.getGpuRequired())
                .gpuMemoryMb(req.getGpuMemoryMb())
                .cpuCores(req.getCpuCores())
                .memoryMb(req.getMemoryMb())
                .storageMb(req.getStorageMb())
                .timeoutSeconds(req.getTimeoutSeconds())
                .maxRetries(req.getMaxRetries())
                .status((short) 1)
                .build();
        exp = experimentRepo.save(exp);

        // 关联课程节
        if (req.getSectionIds() != null) {
            for (Long sectionId : req.getSectionIds()) {
                sectionExperimentRepo.save(SectionExperiment.builder()
                        .sectionId(sectionId).experimentId(exp.getId()).build());
            }
        }

        return toVO(exp);
    }

    @Transactional
    public ExperimentVO update(Long id, ExperimentUpdateReq req) {
        Experiment exp = experimentRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("实验不存在: " + id));

        if (req.getTitle() != null) exp.setTitle(req.getTitle());
        if (req.getDescription() != null) exp.setDescription(req.getDescription());
        if (req.getDifficulty() != null) exp.setDifficulty(req.getDifficulty());
        if (req.getEstimatedMinutes() != null) exp.setEstimatedMinutes(req.getEstimatedMinutes());
        if (req.getExperimentImage() != null) exp.setExperimentImage(req.getExperimentImage());
        if (req.getGuideContent() != null) exp.setGuideContent(req.getGuideContent());
        if (req.getDefaultParams() != null) exp.setDefaultParams(req.getDefaultParams());
        if (req.getGpuRequired() != null) exp.setGpuRequired(req.getGpuRequired());
        if (req.getGpuMemoryMb() != null) exp.setGpuMemoryMb(req.getGpuMemoryMb());
        if (req.getCpuCores() != null) exp.setCpuCores(req.getCpuCores());
        if (req.getMemoryMb() != null) exp.setMemoryMb(req.getMemoryMb());
        if (req.getStorageMb() != null) exp.setStorageMb(req.getStorageMb());
        if (req.getTimeoutSeconds() != null) exp.setTimeoutSeconds(req.getTimeoutSeconds());
        if (req.getMaxRetries() != null) exp.setMaxRetries(req.getMaxRetries());

        return toVO(experimentRepo.save(exp));
    }

    @Transactional
    public void delete(Long id) {
        if (!experimentRepo.existsById(id)) {
            throw new NoSuchElementException("实验不存在: " + id);
        }
        experimentRepo.deleteById(id);
        sectionExperimentRepo.deleteByExperimentId(id);
        paramRepo.deleteByExperimentId(id);
        evalRuleRepo.deleteByExperimentId(id);
        reportTemplateRepo.deleteByExperimentId(id);
    }

    public void enable(Long id) { setStatus(id, (short) 1); }
    public void disable(Long id) { setStatus(id, (short) 0); }

    private void setStatus(Long id, short status) {
        Experiment exp = experimentRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("实验不存在: " + id));
        exp.setStatus(status);
        experimentRepo.save(exp);
    }

    // ==================== Params ====================

    public List<ParamVO> getParams(Long experimentId) {
        return paramRepo.findByExperimentIdOrderBySortOrder(experimentId).stream()
                .map(this::toParamVO).collect(Collectors.toList());
    }

    @Transactional
    public ParamVO addParam(Long experimentId, ParamCreateReq req) {
        ExperimentParam param = ExperimentParam.builder()
                .experimentId(experimentId)
                .paramKey(req.getParamKey()).paramLabel(req.getParamLabel())
                .paramType(req.getParamType()).defaultValue(req.getDefaultValue())
                .minValue(req.getMinValue()).maxValue(req.getMaxValue())
                .step(req.getStep()).options(req.getOptions())
                .unit(req.getUnit()).description(req.getDescription())
                .sortOrder(req.getSortOrder()).build();
        return toParamVO(paramRepo.save(param));
    }

    @Transactional
    public void deleteParam(Long experimentId, Long paramId) {
        paramRepo.deleteById(paramId);
    }

    // ==================== Eval Rules ====================

    public List<EvalRuleVO> getEvalRules(Long experimentId) {
        return evalRuleRepo.findByExperimentIdOrderBySortOrder(experimentId).stream()
                .map(this::toEvalRuleVO).collect(Collectors.toList());
    }

    @Transactional
    public EvalRuleVO addEvalRule(Long experimentId, EvalRuleCreateReq req) {
        EvalRule rule = EvalRule.builder()
                .experimentId(experimentId)
                .ruleName(req.getRuleName()).ruleType(req.getRuleType())
                .weight(req.getWeight()).config(req.getConfig())
                .sortOrder(req.getSortOrder()).build();
        return toEvalRuleVO(evalRuleRepo.save(rule));
    }

    @Transactional
    public void deleteEvalRule(Long experimentId, Long ruleId) {
        evalRuleRepo.deleteById(ruleId);
    }

    // ==================== Report Template ====================

    public ReportTemplateVO getReportTemplate(Long experimentId) {
        return reportTemplateRepo.findByExperimentId(experimentId)
                .map(this::toReportTemplateVO).orElse(null);
    }

    @Transactional
    public ReportTemplateVO saveReportTemplate(Long experimentId, ReportTemplateSaveReq req) {
        ReportTemplate tpl = reportTemplateRepo.findByExperimentId(experimentId)
                .orElse(ReportTemplate.builder().experimentId(experimentId).build());
        tpl.setTitle(req.getTitle());
        tpl.setTemplateText(req.getTemplateText());
        tpl.setRequiredSections(req.getRequiredSections());
        return toReportTemplateVO(reportTemplateRepo.save(tpl));
    }

    // ==================== Conversion helpers ====================

    private ExperimentVO toVO(Experiment e) {
        List<ParamVO> params = paramRepo.findByExperimentIdOrderBySortOrder(e.getId())
                .stream().map(this::toParamVO).collect(Collectors.toList());
        List<EvalRuleVO> rules = evalRuleRepo.findByExperimentIdOrderBySortOrder(e.getId())
                .stream().map(this::toEvalRuleVO).collect(Collectors.toList());
        ReportTemplateVO tpl = reportTemplateRepo.findByExperimentId(e.getId())
                .map(this::toReportTemplateVO).orElse(null);

        return ExperimentVO.builder()
                .id(e.getId()).title(e.getTitle()).description(e.getDescription())
                .module(e.getModule()).labType(e.getLabType()).difficulty(e.getDifficulty())
                .estimatedMinutes(e.getEstimatedMinutes()).experimentImage(e.getExperimentImage())
                .guideContent(e.getGuideContent()).defaultParams(e.getDefaultParams())
                .gpuRequired(e.getGpuRequired()).gpuMemoryMb(e.getGpuMemoryMb())
                .cpuCores(e.getCpuCores()).memoryMb(e.getMemoryMb()).storageMb(e.getStorageMb())
                .timeoutSeconds(e.getTimeoutSeconds()).maxRetries(e.getMaxRetries())
                .status(e.getStatus()).params(params).evalRules(rules).reportTemplate(tpl)
                .createdAt(e.getCreatedAt()).updatedAt(e.getUpdatedAt()).build();
    }

    private ParamVO toParamVO(ExperimentParam p) {
        return ParamVO.builder()
                .id(p.getId()).paramKey(p.getParamKey()).paramLabel(p.getParamLabel())
                .paramType(p.getParamType()).defaultValue(p.getDefaultValue())
                .minValue(p.getMinValue()).maxValue(p.getMaxValue())
                .step(p.getStep()).options(p.getOptions())
                .unit(p.getUnit()).description(p.getDescription())
                .sortOrder(p.getSortOrder()).build();
    }

    private EvalRuleVO toEvalRuleVO(EvalRule r) {
        return EvalRuleVO.builder()
                .id(r.getId()).ruleName(r.getRuleName()).ruleType(r.getRuleType())
                .weight(r.getWeight()).config(r.getConfig()).sortOrder(r.getSortOrder()).build();
    }

    private ReportTemplateVO toReportTemplateVO(ReportTemplate t) {
        ReportTemplateVO vo = new ReportTemplateVO();
        vo.setId(t.getId());
        vo.setTitle(t.getTitle());
        vo.setTemplateText(t.getTemplateText());
        vo.setRequiredSections(t.getRequiredSections());
        return vo;
    }
}
