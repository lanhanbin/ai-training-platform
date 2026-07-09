package com.aitp.lab.service;

import com.aitp.lab.dto.LabDTO.*;
import com.aitp.lab.entity.Dataset;
import com.aitp.lab.repository.DatasetRepository;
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
public class DatasetService {

    private final DatasetRepository datasetRepo;

    public PageResult<DatasetVO> searchAvailable(String keyword, String datasetType,
                                                  int page, int pageSize) {
        Page<Dataset> result = datasetRepo.searchAvailable(
                keyword, datasetType, "PUBLIC", PageRequest.of(page - 1, pageSize));
        return PageResult.<DatasetVO>builder()
                .items(result.getContent().stream().map(this::toVO).collect(Collectors.toList()))
                .total(result.getTotalElements()).page(page).pageSize(pageSize).build();
    }

    public List<DatasetVO> getByExperiment(Long experimentId) {
        return datasetRepo.findByExperimentId(experimentId).stream()
                .map(this::toVO).collect(Collectors.toList());
    }

    public DatasetVO getDetail(Long id) {
        Dataset ds = datasetRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("数据集不存在: " + id));
        return toVO(ds);
    }

    @Transactional
    public DatasetVO create(DatasetCreateReq req) {
        Dataset ds = Dataset.builder()
                .name(req.getName()).description(req.getDescription())
                .datasetType(req.getDatasetType()).storagePath(req.getStoragePath())
                .experimentId(req.getExperimentId()).visibility(req.getVisibility())
                .tags(req.getTags() != null ? req.getTags() : List.of())
                .status((short) 1).build();
        return toVO(datasetRepo.save(ds));
    }

    @Transactional
    public void delete(Long id) {
        if (!datasetRepo.existsById(id)) {
            throw new NoSuchElementException("数据集不存在: " + id);
        }
        datasetRepo.deleteById(id);
    }

    private DatasetVO toVO(Dataset ds) {
        return DatasetVO.builder()
                .id(ds.getId()).name(ds.getName()).description(ds.getDescription())
                .datasetType(ds.getDatasetType()).storagePath(ds.getStoragePath())
                .fileCount(ds.getFileCount()).totalSizeMb(ds.getTotalSizeMb())
                .uploaderId(ds.getUploaderId()).experimentId(ds.getExperimentId())
                .visibility(ds.getVisibility()).tags(ds.getTags())
                .status(ds.getStatus()).createdAt(ds.getCreatedAt()).build();
    }
}
