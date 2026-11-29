package com.mtgchecker.collections.service.impl;

import com.mtgchecker.cards.dto.response.CardPriceResponse;
import com.mtgchecker.cards.dto.response.CardResponse;
import com.mtgchecker.cards.service.ICardService;
import com.mtgchecker.configs.security.SecurityUtil;
import com.mtgchecker.exceptions.BadRequestException;
import com.mtgchecker.exceptions.NotFoundException;
import com.mtgchecker.collections.dto.request.AddCollectionCardRequest;
import com.mtgchecker.collections.dto.request.UpdateCollectionCardRequest;
import com.mtgchecker.collections.dto.request.CreateCollectionRequest;
import com.mtgchecker.collections.dto.response.CollectionSummaryResponse;
import com.mtgchecker.collections.dto.response.CollectionCardResponse;
import com.mtgchecker.collections.entity.CollectionSnapshot;
import com.mtgchecker.collections.entity.CollectionCard;
import com.mtgchecker.collections.entity.UserCollection;
import com.mtgchecker.collections.repository.CollectionSnapshotRepository;
import com.mtgchecker.collections.repository.CollectionCardRepository;
import com.mtgchecker.collections.repository.UserCollectionRepository;
import com.mtgchecker.collections.dto.response.UserCollectionResponse;
import com.mtgchecker.collections.service.ICollectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CollectionServiceImpl implements ICollectionService {

    private final CollectionCardRepository collectionCardRepository;
    private final CollectionSnapshotRepository collectionSnapshotRepository;
    private final UserCollectionRepository collectionRepository;
    private final ICardService cardService;

    @Override
    @Transactional
    public List<UserCollectionResponse> findCollections() {
        String accountId = SecurityUtil.currentAccountId();
        List<UserCollection> collections = collectionRepository.findByAccountIdOrderByNameAsc(accountId);
        if (collections.isEmpty()) {
            collections = List.of(collectionRepository.save(UserCollection.builder()
                    .accountId(accountId)
                    .name("My Collection")
                    .build()));
        }
        return collections.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public UserCollectionResponse createCollection(CreateCollectionRequest request) {
        String accountId = SecurityUtil.currentAccountId();
        String name = request.getName().trim();
        if (collectionRepository.existsByAccountIdAndNameIgnoreCase(accountId, name)) {
            throw new BadRequestException("A collection with this name already exists");
        }
        return toResponse(collectionRepository.save(UserCollection.builder()
                .accountId(accountId)
                .name(name)
                .build()));
    }

    @Override
    @Transactional
    public CollectionSummaryResponse getSummary(String collectionId) {
        UserCollection collection = requireOwnedCollection(collectionId);
        List<CollectionCard> ownedCards = collectionCardRepository.findByCollectionIdOrderByNameAscSetCodeAsc(collection.getId());
        if (ownedCards.isEmpty()) {
            LocalDate today = LocalDate.now();
            CollectionSnapshot snapshot = collectionSnapshotRepository
                    .findByCollectionIdAndSnapshotDate(collection.getId(), today)
                    .orElseGet(() -> CollectionSnapshot.builder()
                            .collectionId(collection.getId())
                            .snapshotDate(today)
                            .totalValueUsd(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                            .totalCardsCount(0)
                            .uniqueCardsCount(0)
                            .build());
            snapshot.setTotalValueUsd(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            snapshot.setTotalCardsCount(0);
            snapshot.setUniqueCardsCount(0);
            collectionSnapshotRepository.save(snapshot);
            return CollectionSummaryResponse.builder()
                    .totalValueUsd(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .totalCardsCount(0)
                    .uniqueCardsCount(0)
                    .deltaValue7d(null)
                    .deltaPercent7d(null)
                    .cards(List.of())
                    .build();
        }

        List<String> ids = ownedCards.stream()
                .map(CollectionCard::getScryfallId)
                .distinct()
                .toList();
        Map<String, CardResponse> printings = cardService.findByIds(ids).stream()
                .collect(Collectors.toMap(CardResponse::getId, Function.identity(), (left, right) -> left));

        BigDecimal totalValue = BigDecimal.ZERO;
        int totalCardsCount = 0;
        List<CollectionCardResponse> cardResponses = new ArrayList<>();

        for (CollectionCard owned : ownedCards) {
            CardResponse printing = printings.get(owned.getScryfallId());
            String price = printing == null ? null : priceForFinish(printing.getPrices(), owned.getFinish());
            CollectionCardResponse resp = toResponse(owned, price, printing);
            cardResponses.add(resp);

            totalCardsCount += owned.getQuantity();
            if (price != null) {
                try {
                    BigDecimal unitPrice = new BigDecimal(price);
                    totalValue = totalValue.add(unitPrice.multiply(BigDecimal.valueOf(owned.getQuantity())));
                } catch (NumberFormatException ignored) {
                }
            }
        }

        totalValue = totalValue.setScale(2, RoundingMode.HALF_UP);
        int uniqueCardsCount = ownedCards.size();

        LocalDate today = LocalDate.now();
        CollectionSnapshot todaySnapshot = collectionSnapshotRepository
                .findByCollectionIdAndSnapshotDate(collection.getId(), today)
                .orElseGet(() -> CollectionSnapshot.builder()
                        .collectionId(collection.getId())
                        .snapshotDate(today)
                        .totalValueUsd(BigDecimal.ZERO)
                        .totalCardsCount(0)
                        .uniqueCardsCount(0)
                        .build());
        todaySnapshot.setTotalValueUsd(totalValue);
        todaySnapshot.setTotalCardsCount(totalCardsCount);
        todaySnapshot.setUniqueCardsCount(uniqueCardsCount);
        collectionSnapshotRepository.save(todaySnapshot);

        LocalDate pastThreshold = today.minusDays(7);
        Optional<CollectionSnapshot> priorSnapshotOpt = collectionSnapshotRepository
                .findTopByCollectionIdAndSnapshotDateLessThanEqualOrderBySnapshotDateDesc(collection.getId(), pastThreshold);

        BigDecimal deltaValue7d = null;
        Double deltaPercent7d = null;
        if (priorSnapshotOpt.isPresent()) {
            CollectionSnapshot prior = priorSnapshotOpt.get();
            deltaValue7d = totalValue.subtract(prior.getTotalValueUsd()).setScale(2, RoundingMode.HALF_UP);
            if (prior.getTotalValueUsd().compareTo(BigDecimal.ZERO) > 0) {
                deltaPercent7d = deltaValue7d
                        .divide(prior.getTotalValueUsd(), 4, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100))
                        .doubleValue();
            }
        }

        return CollectionSummaryResponse.builder()
                .totalValueUsd(totalValue)
                .totalCardsCount(totalCardsCount)
                .uniqueCardsCount(uniqueCardsCount)
                .deltaValue7d(deltaValue7d)
                .deltaPercent7d(deltaPercent7d)
                .cards(cardResponses)
                .build();
    }

    @Override
    @Transactional
    public CollectionCardResponse add(String collectionId, AddCollectionCardRequest request) {
        UserCollection collection = requireOwnedCollection(collectionId);
        CardResponse printing = cardService.findBySetAndCollectorNumber(
                request.getSetCode(),
                request.getCollectorNumber());
        String finish = normalizeFinish(printing, request.getFinish());
        String condition = request.getCondition() != null && !request.getCondition().isBlank()
                ? request.getCondition().trim().toUpperCase()
                : "NM";
        String priceUsd = priceForFinish(printing.getPrices(), finish);
        String acquiredPrice = request.getAcquiredPriceUsd() != null && !request.getAcquiredPriceUsd().isBlank()
                ? request.getAcquiredPriceUsd().trim()
                : priceUsd;

        CollectionCard owned = collectionCardRepository
                .findByCollectionIdAndScryfallIdAndFinish(collection.getId(), printing.getId(), finish)
                .orElseGet(() -> CollectionCard.builder()
                        .collectionId(collection.getId())
                        .scryfallId(printing.getId())
                        .oracleId(printing.getOracleId())
                        .name(printing.getName())
                        .setCode(printing.getSet())
                        .setName(printing.getSetName())
                        .collectorNumber(printing.getCollectorNumber())
                        .lang(printing.getLang())
                        .finish(finish)
                        .condition(condition)
                        .acquiredPriceUsd(acquiredPrice)
                        .storageLocation(request.getStorageLocation())
                        .quantity(0)
                        .build());

        owned.setQuantity(owned.getQuantity() + request.getQuantity());
        if (request.getCondition() != null && !request.getCondition().isBlank()) {
            owned.setCondition(condition);
        }
        if (request.getStorageLocation() != null) {
            owned.setStorageLocation(request.getStorageLocation());
        }
        if (request.getAcquiredPriceUsd() != null && !request.getAcquiredPriceUsd().isBlank()) {
            owned.setAcquiredPriceUsd(request.getAcquiredPriceUsd().trim());
        }

        CollectionCard saved = collectionCardRepository.save(owned);
        return toResponse(saved, priceUsd, printing);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CollectionCardResponse> findAll(String collectionId) {
        UserCollection collection = requireOwnedCollection(collectionId);
        List<CollectionCard> ownedCards = collectionCardRepository.findByCollectionIdOrderByNameAscSetCodeAsc(collection.getId());
        if (ownedCards.isEmpty()) {
            return List.of();
        }
        List<String> ids = ownedCards.stream()
                .map(CollectionCard::getScryfallId)
                .distinct()
                .toList();
        Map<String, CardResponse> printings = cardService.findByIds(ids).stream()
                .collect(Collectors.toMap(CardResponse::getId, Function.identity(), (left, right) -> left));
        return ownedCards.stream()
                .map(owned -> {
                    CardResponse printing = printings.get(owned.getScryfallId());
                    String price = printing == null ? null : priceForFinish(printing.getPrices(), owned.getFinish());
                    return toResponse(owned, price, printing);
                })
                .toList();
    }

    @Override
    @Transactional
    public CollectionCardResponse updateQuantity(String collectionId, String id, UpdateCollectionCardRequest request) {
        UserCollection collection = requireOwnedCollection(collectionId);
        CollectionCard owned = collectionCardRepository.findByIdAndCollectionId(id, collection.getId())
                .orElseThrow(() -> new NotFoundException("Owned card not found: " + id));
        owned.setQuantity(request.getQuantity());
        if (request.getCondition() != null && !request.getCondition().isBlank()) {
            owned.setCondition(request.getCondition().trim().toUpperCase());
        }
        if (request.getStorageLocation() != null) {
            owned.setStorageLocation(request.getStorageLocation());
        }
        if (request.getAcquiredPriceUsd() != null && !request.getAcquiredPriceUsd().isBlank()) {
            owned.setAcquiredPriceUsd(request.getAcquiredPriceUsd().trim());
        }

        CollectionCard saved = collectionCardRepository.save(owned);
        String priceUsd = null;
        CardResponse printing = null;
        try {
            List<CardResponse> printings = cardService.findByIds(List.of(saved.getScryfallId()));
            if (!printings.isEmpty()) {
                printing = printings.getFirst();
                priceUsd = priceForFinish(printing.getPrices(), saved.getFinish());
            }
        } catch (RuntimeException ignored) {
        }
        return toResponse(saved, priceUsd, printing);
    }

    @Override
    @Transactional
    public void delete(String collectionId, String id) {
        UserCollection collection = requireOwnedCollection(collectionId);
        if (!collectionCardRepository.existsByIdAndCollectionId(id, collection.getId())) {
            throw new NotFoundException("Owned card not found: " + id);
        }
        collectionCardRepository.deleteById(id);
    }

    private UserCollection requireOwnedCollection(String collectionId) {
        return collectionRepository.findByIdAndAccountId(collectionId, SecurityUtil.currentAccountId())
                .orElseThrow(() -> new NotFoundException("Collection not found: " + collectionId));
    }

    private UserCollectionResponse toResponse(UserCollection collection) {
        return UserCollectionResponse.builder().id(collection.getId()).name(collection.getName()).build();
    }

    private static String normalizeFinish(CardResponse printing, String finish) {
        if (printing.getFinishes() == null) {
            throw new BadRequestException("Printing has no finishes");
        }
        return printing.getFinishes().stream()
                .filter(available -> available.equalsIgnoreCase(finish))
                .findFirst()
                .orElseThrow(() -> new BadRequestException(
                        "Finish " + finish + " is not available for " + printing.getSet() + " #" + printing.getCollectorNumber()));
    }

    private static String priceForFinish(CardPriceResponse prices, String finish) {
        if (prices == null) {
            return null;
        }
        return switch (finish.toLowerCase()) {
            case "foil" -> prices.getUsdFoil();
            case "etched" -> prices.getUsdEtched();
            default -> prices.getUsd();
        };
    }

    private static CollectionCardResponse toResponse(CollectionCard owned, String priceUsd, CardResponse printing) {
        String totalPriceUsd = null;
        if (priceUsd != null) {
            try {
                BigDecimal unit = new BigDecimal(priceUsd);
                BigDecimal total = unit.multiply(BigDecimal.valueOf(owned.getQuantity()));
                totalPriceUsd = total.setScale(2, RoundingMode.HALF_UP).toString();
            } catch (NumberFormatException ignored) {
            }
        }

        String imageUri = null;
        String rarity = null;
        String manaCost = null;
        if (printing != null) {
            if (printing.getImageUris() != null) {
                imageUri = printing.getImageUris().get("normal");
                if (imageUri == null) {
                    imageUri = printing.getImageUris().get("small");
                }
            }
            rarity = printing.getRarity();
            manaCost = printing.getManaCost();
        }

        return CollectionCardResponse.builder()
                .id(owned.getId())
                .scryfallId(owned.getScryfallId())
                .oracleId(owned.getOracleId())
                .name(owned.getName())
                .setCode(owned.getSetCode())
                .setName(owned.getSetName())
                .collectorNumber(owned.getCollectorNumber())
                .lang(owned.getLang())
                .finish(owned.getFinish())
                .condition(owned.getCondition() != null ? owned.getCondition() : "NM")
                .acquiredPriceUsd(owned.getAcquiredPriceUsd())
                .storageLocation(owned.getStorageLocation())
                .quantity(owned.getQuantity())
                .priceUsd(priceUsd)
                .totalPriceUsd(totalPriceUsd)
                .imageUri(imageUri)
                .rarity(rarity)
                .manaCost(manaCost)
                .build();
    }
}
