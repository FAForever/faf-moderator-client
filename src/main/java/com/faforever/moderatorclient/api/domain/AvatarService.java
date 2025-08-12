package com.faforever.moderatorclient.api.domain;

import com.faforever.commons.api.dto.Avatar;
import com.faforever.commons.api.dto.AvatarAssignment;
import com.faforever.commons.api.elide.ElideNavigator;
import com.faforever.commons.api.elide.ElideNavigatorOnCollection;
import com.faforever.commons.api.elide.ElideNavigatorOnId;
import com.faforever.commons.api.update.AvatarAssignmentUpdate;
import com.faforever.moderatorclient.api.FafApiCommunicationService;
import com.faforever.moderatorclient.api.dto.update.AvatarMetadata;
import com.faforever.moderatorclient.config.EnvironmentProperties;
import com.faforever.moderatorclient.mapstruct.AvatarAssignmentMapper;
import com.faforever.moderatorclient.ui.domain.AvatarAssignmentFX;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@Slf4j
public class AvatarService {
    private final FafApiCommunicationService fafApi;
    private final AvatarAssignmentMapper avatarAssignmentMapper;

    @Autowired
    private final EnvironmentProperties environmentProperties;

    public AvatarService(FafApiCommunicationService fafApi, AvatarAssignmentMapper avatarAssignmentMapper, EnvironmentProperties environmentProperties) {
        this.fafApi = fafApi;
        this.avatarAssignmentMapper = avatarAssignmentMapper;
        this.environmentProperties = environmentProperties;
    }

    public List<Avatar> getAllAvatars() {
        log.trace("Retrieving all avatars");
        ElideNavigatorOnCollection<Avatar> navigator = ElideNavigator.of(Avatar.class)
                .collection()
                .addInclude("assignments")
                .addInclude("assignments.player");

        List<Avatar> allAvatars = new ArrayList<>();
        int page = 1;
        int pageSize = environmentProperties.getMaxResultPageSizeAvatars();
        List<Avatar> currentPage;

        do {
            currentPage = fafApi.getPage(Avatar.class, navigator, pageSize, page++, Collections.emptyMap());
            allAvatars.addAll(currentPage);
        } while (currentPage.size() == pageSize); // stop when the last page has fewer items

        log.trace("Found {} avatars", allAvatars.size());
        return allAvatars;
    }

    private List<Avatar> findAvatarsByAttribute(@NotNull String attribute, @NotNull String pattern) {
        log.debug("Searching for avatars by attribute '{}' with pattern: {}", attribute, pattern);
        ElideNavigatorOnCollection<Avatar> navigator = ElideNavigator.of(Avatar.class)
                .collection()
                .addInclude("assignments")
                .addInclude("assignments.player")
                .setFilter(ElideNavigator.qBuilder().string(attribute).eq(pattern));

        List<Avatar> result = fafApi.getAll(Avatar.class, navigator);
        log.trace("found {} avatars", result.size());
        return result;
    }

    public List<Avatar> findAvatarsById(@NotNull String pattern) {
        return findAvatarsByAttribute("id", pattern);
    }

    public List<Avatar> findAvatarsByTooltip(@NotNull String pattern) {
        return findAvatarsByAttribute("tooltip", pattern);
    }

    public List<Avatar> findAvatarsByAssignedUser(@NotNull String pattern) {
        log.debug("Searching for avatars by assigned player with pattern: {}", pattern);
        boolean isNumeric = pattern.matches("^[0-9]+$");

        ElideNavigatorOnCollection<Avatar> navigator = ElideNavigator.of(Avatar.class)
                .collection()
                .addInclude("assignments")
                .addInclude("assignments.player")
                .setFilter(ElideNavigator.qBuilder().string(isNumeric ? "assignments.player.id" : "assignments.player.login").eq(pattern));

        List<Avatar> result = fafApi.getAll(Avatar.class, navigator);
        log.trace("found {} avatars", result.size());
        return result;
    }

    public void uploadAvatar(String name, String description, File avatarImageFile) {
        fafApi.checkRateLimit();
        HttpEntity<LinkedMultiValueMap<String, Object>> requestEntity = createAvatarMultipartRequest(name, description, avatarImageFile);
        final String route = "/avatars/upload";
        log.debug("Sending API request: {}", route);
        fafApi.getRestTemplate().exchange(
                route,
                HttpMethod.POST,
                requestEntity,
                String.class
        );
    }

    public void reuploadAvatar(String avatarId, String name, String description, File avatarImageFile) {
        fafApi.checkRateLimit();
        HttpEntity<LinkedMultiValueMap<String, Object>> requestEntity = createAvatarMultipartRequest(name, description, avatarImageFile);
        final String route = "/avatars/{0}/upload";
        log.debug("Sending API request: {}", route);
        fafApi.getRestTemplate().exchange(
                route,
                HttpMethod.POST,
                requestEntity,
                String.class,
                avatarId
        );
    }

    public void deleteAvatar(String avatarId) {
        fafApi.checkRateLimit();
        final String route = "/avatars/{0}";
        log.debug("Sending API request: {}", route);
        fafApi.getRestTemplate().delete(route, avatarId);
    }

    public List<Avatar> getAllAvatarsWithPlayerAssignments() {
        return fafApi.getAll(Avatar.class, ElideNavigator.of(Avatar.class)
                .collection()
                .addInclude("assignments")
                .addInclude("assignments.player"));
    }

    public void updateAvatarMetadata(String avatarId, String name, String description) {
        fafApi.patch(ElideNavigator.of(Avatar.class).id(avatarId),
                new Avatar()
                        .setId(avatarId)
                        .setTooltip(name)
                        .setDescription(description));
    }

    @NotNull
    private HttpEntity<LinkedMultiValueMap<String, Object>> createAvatarMultipartRequest(String name, String description, File avatarImageFile) {
        LinkedMultiValueMap<String, Object> map = new LinkedMultiValueMap<>();
        map.add("file", new FileSystemResource(avatarImageFile));
        map.add("metadata", new AvatarMetadata().setName(name).setDescription(description));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        return new HttpEntity<>(map, headers);
    }

    public String createAvatarAssignment(AvatarAssignmentFX avatarAssignmentFX) {
        return createAvatarAssignment(avatarAssignmentMapper.map(avatarAssignmentFX));
    }

    private String createAvatarAssignment(AvatarAssignment avatarAssignment) {
        log.debug("Creating avatar assignment");
        return fafApi.post(ElideNavigator.of(AvatarAssignment.class).collection(), avatarAssignment).getId();
    }

    public void patchAvatarAssignment(AvatarAssignmentFX avatarAssignmentFX) {
        patchAvatarAssignment(avatarAssignmentMapper.map(avatarAssignmentFX));
    }

    private void patchAvatarAssignment(AvatarAssignment avatarAssignment) {
        log.debug("Patching avatar assignment id: {}", avatarAssignment.getId());
        ElideNavigatorOnId<AvatarAssignment> navigator = ElideNavigator.of(AvatarAssignment.class)
                .id(avatarAssignment.getId());
        fafApi.patch(navigator, avatarAssignment);
    }

    public void patchAvatarAssignment(AvatarAssignmentUpdate avatarAssignmentUpdate) {
        log.debug("Patching avatar assignment id: {}", avatarAssignmentUpdate.getId());
        ElideNavigatorOnId<AvatarAssignment> navigator = ElideNavigator.of(AvatarAssignment.class)
                .id(avatarAssignmentUpdate.getId());
        fafApi.patch(navigator, avatarAssignmentUpdate);
    }

    public void removeAvatarAssignment(AvatarAssignmentFX avatarAssignmentFX) {
        removeAvatarAssignment(avatarAssignmentMapper.map(avatarAssignmentFX));
    }

    public void removeAvatarAssignment(AvatarAssignment avatarAssignment) {
        log.debug("Removing avatar assignment id: {}", avatarAssignment.getId());
        ElideNavigatorOnId<AvatarAssignment> navigator = ElideNavigator.of(AvatarAssignment.class)
                .id(avatarAssignment.getId());
        fafApi.delete(navigator);
    }

    public List<Avatar> getAllAvatarsPage(int page, int pageSize) {
        log.trace("Retrieving avatar page {} ({} items per page)", page, pageSize);
        ElideNavigatorOnCollection<Avatar> navigator = ElideNavigator.of(Avatar.class)
                .collection()
                .addInclude("assignments")
                .addInclude("assignments.player");

        return fafApi.getPage(Avatar.class, navigator, pageSize, page, Collections.emptyMap());
    }
}
