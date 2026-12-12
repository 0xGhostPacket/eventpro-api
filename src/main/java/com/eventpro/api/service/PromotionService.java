package com.eventpro.api.service;

import com.eventpro.api.dto.CreatePromotionRequest;
import com.eventpro.api.dto.PromotionResponse;
import com.eventpro.api.entity.Organizer;
import com.eventpro.api.entity.Promotion;
import com.eventpro.api.entity.enums.DiscountType;
import com.eventpro.api.entity.enums.Role;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.InvalidRequestException;
import com.eventpro.api.exception.ResourceNotFoundException;
import com.eventpro.api.mapper.PromotionMapper;
import com.eventpro.api.repository.OrganizerRepository;
import com.eventpro.api.repository.PromotionRepository;
import com.eventpro.api.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PromotionService {

    private final PromotionRepository promotionRepository;
    private final OrganizerRepository organizerRepository;
    private final PromotionMapper promotionMapper;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    @Transactional
    public PromotionResponse create(CreatePromotionRequest request) {
        authenticatedUserProvider.getCurrentUser().ifPresent(user -> {
            if (user.getRole() != Role.ADMIN
                    && (request.organizerId() == null || !request.organizerId().equals(user.getId()))) {
                throw new AccessDeniedException("Organizers can only create promotions for their own organizerId");
            }
        });

        String normalizedCode = request.code().trim().toUpperCase();
        if (promotionRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new BusinessConflictException("Promotion code already exists: " + normalizedCode);
        }
        if (!request.startDate().isBefore(request.endDate())) {
            throw new InvalidRequestException("Promotion startDate must be strictly before endDate");
        }
        if (request.discountType() == DiscountType.PERCENTAGE
                && request.discountValue().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidRequestException("Percentage discount cannot exceed 100");
        }

        Organizer organizer = null;
        if (request.organizerId() != null) {
            organizer = organizerRepository.findById(request.organizerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Organizer not found with id: " + request.organizerId()));
        }

        Promotion promotion = promotionRepository.save(Promotion.builder()
                .code(normalizedCode)
                .discountType(request.discountType())
                .discountValue(request.discountValue().setScale(2, RoundingMode.HALF_UP))
                .startDate(request.startDate())
                .endDate(request.endDate())
                .usageLimit(request.usageLimit())
                .usedCount(0)
                .organizer(organizer)
                .build());

        return promotionMapper.toResponse(promotion);
    }

    @Transactional(readOnly = true)
    public List<PromotionResponse> listAll() {
        return promotionRepository.findAll().stream()
                .map(promotionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PromotionResponse getByCode(String code) {
        Promotion promotion = promotionRepository.findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Promotion not found with code: " + code));
        return promotionMapper.toResponse(promotion);
    }
}
