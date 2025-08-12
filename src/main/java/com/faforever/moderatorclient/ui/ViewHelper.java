package com.faforever.moderatorclient.ui;

import com.faforever.commons.api.dto.Map;
import com.faforever.commons.api.dto.*;
import com.faforever.moderatorclient.api.FafApiCommunicationService;
import com.faforever.moderatorclient.api.domain.MessagesService;
import com.faforever.moderatorclient.api.domain.TutorialService;
import com.faforever.moderatorclient.api.domain.UserService;
import com.faforever.moderatorclient.api.domain.VotingService;
import com.faforever.moderatorclient.config.local.LocalPreferences;
import com.faforever.moderatorclient.ui.caches.LargeThumbnailCache;
import com.faforever.moderatorclient.ui.data_cells.TextAreaTableCell;
import com.faforever.moderatorclient.ui.data_cells.UrlImageViewTableCell;
import com.faforever.moderatorclient.ui.domain.*;
import com.faforever.moderatorclient.ui.main_window.SmurfManagementController;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.faforever.moderatorclient.ui.domain.UniqueIdAssignmentFx;

import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableSet;
import javafx.collections.transformation.SortedList;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.CheckBoxTableCell;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.control.cell.TreeItemPropertyValueFactory;
import javafx.scene.image.ImageView;
import javafx.scene.input.*;
import javafx.geometry.Pos;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import java.time.Duration;
import java.time.LocalDate;
import javafx.scene.text.TextAlignment;
import javafx.scene.text.TextFlow;
import javafx.stage.Stage;
import javafx.util.Callback;
import javafx.util.StringConverter;
import javafx.util.converter.DefaultStringConverter;
import lombok.extern.slf4j.Slf4j;
import org.apache.maven.artifact.versioning.ComparableVersion;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.io.*;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import javafx.application.Platform;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import com.faforever.moderatorclient.ui.domain.UniqueIdFx;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.faforever.commons.api.dto.GroupPermission.ROLE_ADMIN_ACCOUNT_NAME_CHANGE;

@Component
@Slf4j
public class ViewHelper {

    private static LargeThumbnailCache largeThumbnailCache;

    private static SmurfManagementController smurfManagementController;

    private static final java.util.Map<String, List<UserNoteFX>> noteCache = new ConcurrentHashMap<>();
    private static final Set<String> noteLoadingInFlight = ConcurrentHashMap.newKeySet();

    private static final DateTimeFormatter DT_DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DT_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DT_UID = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public ViewHelper(SmurfManagementController smurfManagementController, LargeThumbnailCache largeThumbnailCache) {
        ViewHelper.smurfManagementController = smurfManagementController;
        ViewHelper.largeThumbnailCache = largeThumbnailCache;
    }

    /**
     * Adds a context menu to a table view for predefined columns (with extractors for the columns)
     *
     * @param tableView  that the context menu will be added to
     * @param extractors contains a map of columns to copy along with a value extraction function
     */
    @SuppressWarnings("unchecked")
    public static <T> ContextMenu applyCopyContextMenus(TableView<T> tableView, java.util.Map<TableColumn<T, ?>, Function<T, ?>> extractors) {
        ContextMenu contextMenu = tableView.getContextMenu() == null ? new ContextMenu() : tableView.getContextMenu();

        for (TableColumn<?, ?> column : tableView.getColumns()) {
            if (extractors.containsKey(column)) {
                MenuItem menuItem = buildCopyContextMenuItem(column.getText(), () -> {
                    T selectedItem = (T) column.getTableView().getSelectionModel().getSelectedItem();
                    if (selectedItem == null) {
                        return null;
                    }

                    return extractors.get(column).apply(selectedItem);
                });

                contextMenu.getItems().add(menuItem);
            }
        }

        tableView.setContextMenu(contextMenu);

        return contextMenu;
    }

    private static MenuItem buildCopyContextMenuItem(String baseText, Supplier<?> supplier) {
        MenuItem menuItem = new MenuItem("Copy " + baseText);
        menuItem.setOnAction(event -> {
            final Clipboard clipboard = Clipboard.getSystemClipboard();
            final ClipboardContent content = new ClipboardContent();

            Object o = supplier.get();

            if (o != null) {
                String str = o.toString();
                if (str.startsWith("[") && str.endsWith("]")) {
                    String modifiedString = str.substring(1, str.length() - 1);
                    modifiedString = modifiedString.replace(", ", "\n");
                    content.putString(modifiedString);
                } else {
                    content.putString(str);
                }
                clipboard.setContent(content);
            }
        });
        return menuItem;
    }

    public static void buildAvatarTableView(TableView<AvatarFX> tableView, ObservableList<AvatarFX> data) {
        tableView.setItems(data);
        HashMap<TableColumn<AvatarFX, ?>, Function<AvatarFX, ?>> extractors = new HashMap<>();

        TableColumn<AvatarFX, Number> numberColumn = new TableColumn<>("#");
        numberColumn.setCellValueFactory(o -> new ReadOnlyIntegerWrapper(tableView.getItems().indexOf(o.getValue()) + 1));
        numberColumn.setMinWidth(25);
        tableView.getColumns().add(numberColumn);

        TableColumn<AvatarFX, String> idColumn = new TableColumn<>("Avatar ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setMinWidth(50);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, AvatarFX::getId);

        TableColumn<AvatarFX, String> previewColumn = new TableColumn<>("Preview");
        previewColumn.setCellValueFactory(o -> o.getValue().urlProperty());
        previewColumn.setCellFactory(param -> new UrlImageViewTableCell<>());
        previewColumn.setMinWidth(50);
        tableView.getColumns().add(previewColumn);

        TableColumn<AvatarFX, String> tooltipColumn = new TableColumn<>("Tooltip");
        tooltipColumn.setCellValueFactory(o -> o.getValue().tooltipProperty());
        tooltipColumn.setMinWidth(50);
        tableView.getColumns().add(tooltipColumn);
        extractors.put(tooltipColumn, AvatarFX::getTooltip);

        TableColumn<AvatarFX, String> descriptionColumn = new TableColumn<>("Description");
        descriptionColumn.setCellValueFactory(o -> o.getValue().descriptionProperty());
        descriptionColumn.setMinWidth(250);
        tableView.getColumns().add(descriptionColumn);
        extractors.put(descriptionColumn, AvatarFX::getDescription);

        TableColumn<AvatarFX, OffsetDateTime> changeTimeColumn = new TableColumn<>("Created");
        changeTimeColumn.setCellValueFactory(o -> o.getValue().createTimeProperty());
        changeTimeColumn.setCellFactory(offsetDateTimeCellFactory(DT_DATETIME));
        changeTimeColumn.setMinWidth(180);
        tableView.getColumns().add(changeTimeColumn);

        TableColumn<AvatarFX, OffsetDateTime> ageColumn = new TableColumn<>("Age");
        ageColumn.setCellValueFactory(o -> o.getValue().createTimeProperty());
        ageColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(OffsetDateTime item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : formatAge(item));
            }
        });
        ageColumn.setComparator(Comparator.nullsLast(Comparator.reverseOrder()));
        ageColumn.setMinWidth(90);
        tableView.getColumns().add(ageColumn);
        extractors.put(ageColumn, avatarFX -> formatAge(avatarFX.getCreateTime()));

        TableColumn<AvatarFX, String> urlColumn = new TableColumn<>("URL");
        urlColumn.setCellValueFactory(o -> o.getValue().urlProperty());
        urlColumn.setMinWidth(50);
        tableView.getColumns().add(urlColumn);
        extractors.put(urlColumn, AvatarFX::getUrl);

        TableColumn<AvatarFX, Number> assignmentsColumn = new TableColumn<>("Assignments");
        assignmentsColumn.setCellValueFactory(o -> Bindings.size(o.getValue().getAssignments()));
        assignmentsColumn.setMinWidth(90);
        tableView.getColumns().add(assignmentsColumn);

        TableColumn<AvatarFX, Number> inUseColumn = new TableColumn<>("In use");
        inUseColumn.setCellValueFactory(o -> Bindings.createIntegerBinding(
                () -> (int) o.getValue().getAssignments().stream().filter(AvatarAssignmentFX::isSelected).count(),
                o.getValue().getAssignments()));
        inUseColumn.setMinWidth(60);
        tableView.getColumns().add(inUseColumn);

        applyCopyContextMenus(tableView, extractors);
    }

    public static void bindMapTreeViewToImageView(TreeTableView<MapTableItemAdapter> mapTreeView, ImageView imageView) {
        mapTreeView.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue == null || newValue.getValue() == null) {
                imageView.setImage(null);
                return;
            }
            URL thumbnailUrlLarge = newValue.getValue().getThumbnailUrlLarge();
            if (thumbnailUrlLarge != null) {
                imageView.setImage(largeThumbnailCache.fromIdAndString(newValue.getValue().getId(), thumbnailUrlLarge.toString()));
            } else {
                imageView.setImage(null);
            }
        });
    }

    public static void buildAvatarAssignmentTableView(TableView<AvatarAssignmentFX> tableView, ObservableList<AvatarAssignmentFX> data, @Nullable Consumer<AvatarAssignmentFX> onRemove) {
        tableView.setItems(data);
        HashMap<TableColumn<AvatarAssignmentFX, ?>, Function<AvatarAssignmentFX, ?>> extractors = new HashMap<>();

        TableColumn<AvatarAssignmentFX, String> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setMinWidth(50);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, AvatarAssignmentFX::getId);

        TableColumn<AvatarAssignmentFX, String> userIdColumn = new TableColumn<>("User ID");
        userIdColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(
                Optional.ofNullable(param.getValue())
                        .map(avatarAssignment -> avatarAssignment.getPlayer().getId())
                        .orElse(""))
        );
        userIdColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        userIdColumn.setMinWidth(50);
        tableView.getColumns().add(userIdColumn);
        extractors.put(userIdColumn, avatarAssignmentFX -> avatarAssignmentFX.getPlayer().getId());

        TableColumn<AvatarAssignmentFX, String> userNameColumn = new TableColumn<>("User name");
        userNameColumn.setCellValueFactory(o -> o.getValue().playerProperty().get().representationProperty());
        userNameColumn.setMinWidth(150);
        tableView.getColumns().add(userNameColumn);
        extractors.put(userNameColumn, avatarAssignmentFX -> avatarAssignmentFX.getPlayer().getLogin());

        TableColumn<AvatarAssignmentFX, Boolean> selectedColumn = new TableColumn<>("Selected");
        selectedColumn.setCellValueFactory(o -> o.getValue().selectedProperty());
        selectedColumn.setMinWidth(50);
        tableView.getColumns().add(selectedColumn);

        TableColumn<AvatarAssignmentFX, OffsetDateTime> expiresAtColumn = new TableColumn<>("Expires at");
        expiresAtColumn.setCellValueFactory(o -> o.getValue().expiresAtProperty());
        expiresAtColumn.setMinWidth(180);
        tableView.getColumns().add(expiresAtColumn);
        extractors.put(expiresAtColumn, AvatarAssignmentFX::getExpiresAt);

        TableColumn<AvatarAssignmentFX, OffsetDateTime> assignedAtColumn = new TableColumn<>("Assigned at");
        assignedAtColumn.setCellValueFactory(o -> o.getValue().createTimeProperty());
        assignedAtColumn.setMinWidth(180);
        tableView.getColumns().add(assignedAtColumn);

        TableColumn<AvatarAssignmentFX, AvatarAssignmentFX> removeColumn = new TableColumn<>("Remove");
        removeColumn.setMinWidth(90);
        removeColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(param.getValue()));
        removeColumn.setCellFactory(param -> new TableCell<AvatarAssignmentFX, AvatarAssignmentFX>() {

            @Override
            protected void updateItem(AvatarAssignmentFX item, boolean empty) {
                super.updateItem(item, empty);
                if (!empty) {
                    Button button = new Button("Remove");
                    button.setOnMouseClicked(event -> onRemove.accept(item));
                    button.setTextFill(Color.rgb(200, 10, 10));

                    setGraphic(button);
                    return;
                }
                setGraphic(null);
            }
        });
        tableView.getColumns().add(removeColumn);

        applyCopyContextMenus(tableView, extractors);
    }

    public static void buildBanTableView(TableView<BanInfoFX> tableView, ObservableList<BanInfoFX> data, boolean showAffectedPlayerInfo, LocalPreferences localPreferences, @Nullable UserService userService, @Nullable UiService uiService) {
        tableView.setItems(data);
        HashMap<TableColumn<BanInfoFX, ?>, Function<BanInfoFX, ?>> extractors = new HashMap<>();

        TableColumn<BanInfoFX, String> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, BanInfoFX::getId);

        TableColumn<BanInfoFX, BanLevel> banLevelColumn = new TableColumn<>("Level");
        banLevelColumn.setCellValueFactory(o -> o.getValue().levelProperty());
        tableView.getColumns().add(banLevelColumn);
        extractors.put(banLevelColumn, BanInfoFX::getLevel);

        TableColumn<BanInfoFX, BanStatus> banStatusColumn = new TableColumn<>("Status");
        banStatusColumn.setCellValueFactory(o -> o.getValue().banStatusProperty());
        tableView.getColumns().add(banStatusColumn);
        extractors.put(banStatusColumn, BanInfoFX::getBanStatus);

        TableColumn<BanInfoFX, String> banDurationColumn = new TableColumn<>("Duration");
        banDurationColumn.setCellValueFactory(o -> Bindings.createStringBinding(() -> {
            BanInfoFX banInfo = o.getValue();
            return switch (banInfo.getDuration()) {
                case PERMANENT -> "PERMANENT";
                case TEMPORARY -> formatCompactBanDuration(banInfo);
            };
        }, o.getValue().durationProperty()));
        tableView.getColumns().add(banDurationColumn);
        extractors.put(banDurationColumn, BanInfoFX::getDuration);

        if (showAffectedPlayerInfo) {
            TableColumn<BanInfoFX, String> affectedPlayerColumn = new TableColumn<>("Affected Player");
            affectedPlayerColumn.setCellValueFactory(o -> o.getValue().getPlayer().representationProperty());

            affectedPlayerColumn.setCellFactory(column -> {
                TableCell<BanInfoFX, String> cell = new TableCell<>() {
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        if (!empty && getTableRow() != null && getTableRow().getItem() != null) {
                            PlayerFX player = getTableRow().getItem().getPlayer();
                            setStyle(getBanColor(player));
                        }
                        setText(item);
                    }
                };
                if (userService != null) {
                    installNoteTooltipAndMenu(cell, () -> {
                        TableRow<BanInfoFX> row = cell.getTableRow();
                        BanInfoFX ban = row != null ? row.getItem() : null;
                        PlayerFX player = ban != null ? ban.getPlayer() : null;
                        return player != null ? List.of(player) : Collections.emptyList();
                    }, userService, uiService);
                }
                return cell;
            });

            tableView.getColumns().add(affectedPlayerColumn);
            extractors.put(affectedPlayerColumn, banInfoFX -> banInfoFX.getPlayer().getLogin());
        }

        TableColumn<BanInfoFX, String> expiresAtColumn = new TableColumn<>("Expires at");
        expiresAtColumn.setCellValueFactory(o -> Bindings.createStringBinding(() -> formatBanExpiresAt(o.getValue().getExpiresAt()),
                o.getValue().expiresAtProperty()));
        tableView.getColumns().add(expiresAtColumn);
        extractors.put(expiresAtColumn, BanInfoFX::getExpiresAt);

        TableColumn<BanInfoFX, String> reasonColumn = new TableColumn<>("Reason");
        reasonColumn.setCellValueFactory(o -> o.getValue().reasonProperty());
        tableView.getColumns().add(reasonColumn);
        extractors.put(reasonColumn, BanInfoFX::getReason);

        TableColumn<BanInfoFX, String> authorColumn = new TableColumn<>("Author");
        authorColumn.setCellValueFactory(o -> Bindings.createStringBinding(() -> {
            PlayerFX author = o.getValue().getAuthor();
            return author == null ? null : author.getRepresentation();
        }, o.getValue().authorProperty()));
        tableView.getColumns().add(authorColumn);
        extractors.put(authorColumn, banInfoFX -> banInfoFX.getAuthor().getLogin());

        TableColumn<BanInfoFX, String> revokeReasonColumn = new TableColumn<>("Revocation Reason");
        revokeReasonColumn.setCellValueFactory(o -> o.getValue().revokeReasonProperty());
        revokeReasonColumn.setMinWidth(250);
        tableView.getColumns().add(revokeReasonColumn);
        extractors.put(revokeReasonColumn, BanInfoFX::getRevokeReason);

        TableColumn<BanInfoFX, String> revokeAuthorColumn = new TableColumn<>("Revocation Author");
        revokeAuthorColumn.setCellValueFactory(o -> Bindings.createStringBinding(() -> {
            PlayerFX revokeAuthor = o.getValue().getRevokeAuthor();
            return revokeAuthor == null ? null : revokeAuthor.getLogin();
        }, o.getValue().revokeAuthorProperty()));
        revokeAuthorColumn.setMinWidth(150);
        tableView.getColumns().add(revokeAuthorColumn);
        extractors.put(revokeAuthorColumn, banInfoFX -> banInfoFX.getRevokeAuthor() == null ? null : banInfoFX.getRevokeAuthor().getLogin());

        TableColumn<BanInfoFX, OffsetDateTime> revocationAtColumn = new TableColumn<>("Revocation at");
        revocationAtColumn.setCellValueFactory(o -> o.getValue().revokeTimeProperty());
        revocationAtColumn.setMinWidth(180);
        tableView.getColumns().add(revocationAtColumn);
        extractors.put(revocationAtColumn, BanInfoFX::getRevokeTime);

        TableColumn<BanInfoFX, OffsetDateTime> changeTimeColumn = new TableColumn<>("Created Time");
        changeTimeColumn.setCellFactory(offsetDateTimeCellFactory(DT_DATETIME));
        changeTimeColumn.setCellValueFactory(new PropertyValueFactory<>("createTime"));
        changeTimeColumn.setMinWidth(180);
        tableView.getColumns().add(changeTimeColumn);

        TableColumn<BanInfoFX, OffsetDateTime> updateTimeColumn = new TableColumn<>("Update Time");
        updateTimeColumn.setCellFactory(offsetDateTimeCellFactory(DT_DATETIME));
        updateTimeColumn.setCellValueFactory(new PropertyValueFactory<>("updateTime"));
        updateTimeColumn.setMinWidth(180);
        tableView.getColumns().add(updateTimeColumn);

        applyCopyContextMenus(tableView, extractors);
    }

    private static String formatCompactBanDuration(BanInfoFX banInfo) {
        if (banInfo.getCreateTime() == null || banInfo.getExpiresAt() == null) {
            return "";
        }

        Duration duration = Duration.between(banInfo.getCreateTime(), banInfo.getExpiresAt());
        if (duration.isNegative() || duration.isZero()) {
            return "0d";
        }

        long totalHours = duration.toHours();
        if (totalHours < 24) {
            return totalHours + "h";
        }

        long totalDays = (long) Math.ceil(totalHours / 24.0);
        long years = totalDays / 365;
        long remainingDays = totalDays % 365;
        long months = remainingDays / 30;
        long days = remainingDays % 30;

        List<String> parts = new ArrayList<>();
        if (years > 0) {
            parts.add(years + "y");
        }
        if (months > 0) {
            parts.add(months + "m");
        }
        if (years == 0 && days > 0) {
            parts.add(days + "d");
        }
        if (parts.isEmpty()) {
            parts.add(totalDays + "d");
        }

        return String.join(" ", parts);
    }

    public static void buildNameHistoryTableView(TableView<NameRecordFX> tableView, ObservableList<NameRecordFX> data) {
        tableView.setItems(data);
        HashMap<TableColumn<NameRecordFX, ?>, Function<NameRecordFX, ?>> extractors = new HashMap<>();

        TableColumn<NameRecordFX, String> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setMinWidth(50);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, NameRecordFX::getId);

        TableColumn<NameRecordFX, OffsetDateTime> changeTimeColumn = new TableColumn<>("Change Time");
        changeTimeColumn.setCellFactory(offsetDateTimeCellFactory(DT_DATETIME));
        changeTimeColumn.setCellValueFactory(o -> o.getValue().changeTimeProperty());
        changeTimeColumn.setMinWidth(180);
        tableView.getColumns().add(changeTimeColumn);
        extractors.put(changeTimeColumn, NameRecordFX::getChangeTime);

        TableColumn<NameRecordFX, String> nameColumn = new TableColumn<>("Previous Name");
        nameColumn.setCellValueFactory(o -> o.getValue().nameProperty());
        nameColumn.setMinWidth(200);
        tableView.getColumns().add(nameColumn);
        extractors.put(nameColumn, NameRecordFX::getName);

        applyCopyContextMenus(tableView, extractors);
    }

    /**
     * @param tableView  The tableView to be populated
     * @param data       data to be put in the tableView
     * @param showKiller whether to show the killer
     */
    public static void buildTeamkillTableView(@NotNull TableView<TeamkillFX> tableView, @NotNull ObservableList<TeamkillFX> data, boolean showKiller) {
        tableView.setItems(data);
        HashMap<TableColumn<TeamkillFX, ?>, Function<TeamkillFX, ?>> extractors = new HashMap<>();

        TableColumn<TeamkillFX, String> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setMinWidth(50);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, TeamkillFX::getId);

        if (showKiller) {
            TableColumn<TeamkillFX, String> killerColumn = new TableColumn<>("Killer");
            killerColumn.setCellValueFactory(o -> o.getValue().teamkillerProperty().get().representationProperty());
            killerColumn.setMinWidth(180);
            tableView.getColumns().add(killerColumn);
            extractors.put(killerColumn, teamkillFX -> teamkillFX.getTeamkiller().getLogin());
        }

        TableColumn<TeamkillFX, String> victimColumn = new TableColumn<>("Victim");
        victimColumn.setCellValueFactory(o -> o.getValue().victimProperty().get().representationProperty());
        victimColumn.setMinWidth(180);
        tableView.getColumns().add(victimColumn);
        extractors.put(victimColumn, teamkillFX -> teamkillFX.getVictim().getLogin());

        TableColumn<TeamkillFX, String> gameIdColumn = new TableColumn<>("Game ID");
        gameIdColumn.setCellValueFactory(o -> o.getValue().gameProperty().get().idProperty());
        gameIdColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        gameIdColumn.setMinWidth(100);
        tableView.getColumns().add(gameIdColumn);
        extractors.put(gameIdColumn, teamkillFX -> teamkillFX.getGame().getId());

        TableColumn<TeamkillFX, Number> gameTimeColumn = new TableColumn<>("Game Time");
        gameTimeColumn.setCellValueFactory(o -> o.getValue().gameTimeProperty());
        gameTimeColumn.setMinWidth(100);
        tableView.getColumns().add(gameTimeColumn);
        extractors.put(gameTimeColumn, TeamkillFX::getGameTime);

        TableColumn<TeamkillFX, OffsetDateTime> reportedAtColumn = new TableColumn<>("Reported At");
        reportedAtColumn.setCellValueFactory(o -> o.getValue().reportedAtProperty());
        reportedAtColumn.setMinWidth(180);
        tableView.getColumns().add(reportedAtColumn);
        extractors.put(reportedAtColumn, TeamkillFX::getReportedAt);

        applyCopyContextMenus(tableView, extractors);
    }

    private static <T> TableCell<T, PlayerFX> playerFXCellFactory(TableColumn<T, PlayerFX> ignored, Function<PlayerFX, String> textExtractor) {
        return new TableCell<T, PlayerFX>() {
            Tooltip tooltip = new Tooltip();

            {
                setTooltip(tooltip);
                setTextAlignment(TextAlignment.RIGHT);
            }

            @Override
            protected void updateItem(PlayerFX item, boolean empty) {
                super.updateItem(item, empty);

                if (item == null) {
                    setText("");
                    setStyle("");
                    tooltip.setText("");
                } else {
                    setText(textExtractor.apply(item));

                    if (item.getBans().isEmpty()) {
                        tooltip.setText("No bans");
                    } else {

                        if (item.getBans().stream()
                                .anyMatch(banInfo -> banInfo.getLevel() == BanLevel.GLOBAL
                                        && banInfo.getBanStatus() == BanStatus.BANNED
                                        && banInfo.getDuration() == BanDurationType.PERMANENT)) {
                            tooltip.setText("Permanent global ban");
                        } else if (item.getBans().stream()
                                .anyMatch(banInfo -> banInfo.getLevel() == BanLevel.CHAT
                                        && banInfo.getBanStatus() == BanStatus.BANNED
                                        && banInfo.getDuration() == BanDurationType.PERMANENT)) {
                            tooltip.setText("Permanent chat ban");
                        } else if (item.getBans().stream()
                                .anyMatch(banInfo -> banInfo.getLevel() == BanLevel.VAULT
                                        && banInfo.getBanStatus() == BanStatus.BANNED
                                        && banInfo.getDuration() == BanDurationType.PERMANENT)) {
                            tooltip.setText("Permanent vault ban");
                        } else if (item.getBans().stream()
                                .allMatch(banInfo -> banInfo.getBanStatus() == BanStatus.EXPIRED || banInfo.getBanStatus() == BanStatus.DISABLED)) {
                            tooltip.setText("Expired ban");
                        } else {
                            tooltip.setText("Temporary ban");
                        }
                    }
                }
            }
        };
    }

    private static <T> void installNoteTooltipAndMenu(
            TableCell<T, ?> cell,
            Supplier<List<PlayerFX>> playersSupplier,
            UserService userService,
            @Nullable UiService uiService
    ) {
        Tooltip tooltip = new Tooltip();
        tooltip.setMaxWidth(400);
        tooltip.setWrapText(true);
        tooltip.setShowDelay(javafx.util.Duration.millis(500));
        cell.setTooltip(tooltip);

        cell.addEventHandler(MouseEvent.MOUSE_ENTERED, event -> {
            List<PlayerFX> players = playersSupplier.get();
            if (players == null || players.isEmpty()) {
                tooltip.setText("");
                return;
            }
            List<String> ids = players.stream()
                    .filter(p -> p != null && p.getId() != null)
                    .map(PlayerFX::getId)
                    .toList();
            if (ids.isEmpty()) {
                tooltip.setText("");
                return;
            }
            if (ids.stream().allMatch(noteCache::containsKey)) {
                tooltip.setText(buildMultiPlayerNoteText(players));
                return;
            }
            tooltip.setText("Loading notes…");
            ids.stream()
                    .filter(id -> !noteCache.containsKey(id) && noteLoadingInFlight.add(id))
                    .forEach(id -> CompletableFuture.supplyAsync(() -> userService.getUserNotes(id))
                            .thenAccept(notes -> Platform.runLater(() -> {
                                noteCache.put(id, notes);
                                noteLoadingInFlight.remove(id);
                                List<PlayerFX> current = playersSupplier.get();
                                if (current != null && current.stream().anyMatch(p -> id.equals(p != null ? p.getId() : null))) {
                                    List<String> currentIds = current.stream()
                                            .filter(p -> p != null && p.getId() != null)
                                            .map(PlayerFX::getId)
                                            .toList();
                                    if (currentIds.stream().allMatch(noteCache::containsKey)) {
                                        tooltip.setText(buildMultiPlayerNoteText(current));
                                    }
                                }
                            }))
                            .exceptionally(e -> {
                                noteLoadingInFlight.remove(id);
                                log.warn("Failed to load notes for player {}", id, e);
                                Platform.runLater(() -> {
                                    List<PlayerFX> current = playersSupplier.get();
                                    if (current != null && current.stream().anyMatch(p -> id.equals(p != null ? p.getId() : null))) {
                                        tooltip.setText("Failed to load notes");
                                    }
                                });
                                return null;
                            })
                    );
        });

        if (uiService != null) {
            cell.addEventFilter(ContextMenuEvent.CONTEXT_MENU_REQUESTED, event -> {
                event.consume();
                TableView<?> tv = cell.getTableView();
                ContextMenu tableMenu = tv != null ? tv.getContextMenu() : null;
                if (tableMenu == null) return;

                List<PlayerFX> players = playersSupplier.get();
                List<MenuItem> noteItems = new ArrayList<>();

                if (players != null && !players.isEmpty()) {
                    noteItems.add(new SeparatorMenuItem());
                    if (players.size() == 1) {
                        buildNoteMenuItems(noteItems, players.get(0), userService, uiService);
                    } else {
                        for (PlayerFX player : players) {
                            if (player == null) continue;
                            Menu playerMenu = new Menu(player.getLogin() != null ? player.getLogin() : "?");
                            buildNoteMenuItems(playerMenu.getItems(), player, userService, uiService);
                            noteItems.add(playerMenu);
                        }
                    }
                }

                if (!noteItems.isEmpty()) {
                    tableMenu.getItems().addAll(noteItems);
                    tableMenu.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, new javafx.event.EventHandler<javafx.stage.WindowEvent>() {
                        @Override
                        public void handle(javafx.stage.WindowEvent e) {
                            tableMenu.getItems().removeAll(noteItems);
                            tableMenu.removeEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, this);
                        }
                    });
                }

                tableMenu.show(cell, event.getScreenX(), event.getScreenY());
            });
        }
    }

    private static String buildMultiPlayerNoteText(List<PlayerFX> players) {
        if (players.size() == 1) {
            PlayerFX p = players.get(0);
            if (p == null || p.getId() == null) return "No notes";
            return ViewHelperFormatters.formatNotes(noteCache.getOrDefault(p.getId(), Collections.emptyList()));
        }
        StringBuilder sb = new StringBuilder();
        for (PlayerFX p : players) {
            if (p == null || p.getId() == null) continue;
            sb.append("[").append(p.getLogin()).append("]\n");
            sb.append(ViewHelperFormatters.formatNotes(noteCache.getOrDefault(p.getId(), Collections.emptyList()))).append("\n\n");
        }
        return sb.toString().trim();
    }

    private static void buildNoteMenuItems(
            List<MenuItem> items,
            PlayerFX player,
            UserService userService,
            UiService uiService
    ) {
        if (player == null || player.getId() == null) return;
        MenuItem addItem = new MenuItem("Add note");
        addItem.setOnAction(e -> openNoteDialog(null, player, userService, uiService));
        items.add(addItem);
        List<UserNoteFX> notes = noteCache.get(player.getId());
        if (notes != null && !notes.isEmpty()) {
            items.add(new SeparatorMenuItem());
            notes.stream()
                    .sorted(Comparator.<UserNoteFX, OffsetDateTime>comparing(
                            n -> n.getCreateTime() != null ? n.getCreateTime() : OffsetDateTime.MIN)
                            .reversed())
                    .forEach(note -> {
                        String date = note.getCreateTime() != null ? DT_DATE.format(note.getCreateTime()) : "?";
                        String author = note.getAuthor() != null ? note.getAuthor().getLogin() : "?";
                        String label = "[" + date + "] " + author + ": " + truncateNote(note.getNote(), 40);
                        MenuItem editItem = new MenuItem("Edit: " + label);
                        editItem.setOnAction(e -> openNoteDialog(note, player, userService, uiService));
                        items.add(editItem);
                        MenuItem deleteItem = new MenuItem("Delete: " + label);
                        deleteItem.setOnAction(e -> deleteNote(note, player, userService));
                        items.add(deleteItem);
                    });
        }
    }

    private static void openNoteDialog(
            @Nullable UserNoteFX note,
            PlayerFX player,
            UserService userService,
            UiService uiService
    ) {
        UserNoteController controller = uiService.loadFxml("ui/userNote.fxml");
        if (note == null) {
            UserNoteFX newNote = new UserNoteFX();
            newNote.setPlayer(player);
            controller.setUserNoteFX(newNote);
            controller.addPostedListener(posted -> noteCache.remove(player.getId()));
        } else {
            controller.setUserNoteFX(note);
        }
        Stage stage = new Stage();
        stage.setTitle(note == null ? "Add note" : "Edit note");
        stage.setScene(new Scene(controller.getRoot()));
        stage.showAndWait();
        noteCache.remove(player.getId());
    }

    private static void deleteNote(UserNoteFX note, PlayerFX player, UserService userService) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete note");
        confirm.setHeaderText("Delete note?");
        confirm.setContentText(note.getNote());
        confirm.showAndWait().ifPresent(result -> {
            if (result == ButtonType.OK) {
                CompletableFuture.runAsync(() -> userService.deleteUserNote(note.getId()))
                        .thenRun(() -> Platform.runLater(() -> noteCache.remove(player.getId())))
                        .exceptionally(e -> {
                            log.warn("Failed to delete note {}", note.getId(), e);
                            return null;
                        });
            }
        });
    }

    private static String truncateNote(String text, int maxLen) {
        if (text == null) return "";
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "…";
    }

    public static void loadForceRenameDialog(UiService uiService, PlayerFX playerFX) {
        ForceRenameController forceRenameController = uiService.loadFxml("ui/forceRename.fxml");
        forceRenameController.setPlayer(playerFX);
        Stage newCategoryDialog = new Stage();
        newCategoryDialog.setTitle("Force rename");
        newCategoryDialog.setScene(new Scene(forceRenameController.getRoot()));
        newCategoryDialog.showAndWait();
    }

    private static void writeToFile(String fileName, String element) {
        try {
            Scanner scanner = new Scanner(new File(fileName));
            try (FileWriter fw = new FileWriter(fileName, true)) {
                boolean alreadyExists = false;
                while (scanner.hasNextLine()) {
                    try {
                        String line = scanner.nextLine();
                        if (line.equals(element)) {
                            alreadyExists = true;
                            break;
                        }
                    } catch (Exception e) {
                        log.debug("Error reading line from file", e);
                    }
                }
                if (alreadyExists) {
                    log.debug(element + " already exists.");
                } else {
                    fw.write(element + "\n");
                    fw.flush();
                    log.debug(element + " was added.");
                }
            }
        } catch (IOException e) {
            log.debug("Failed to write to file", e);
        }
    }

    private static double calculateMaxTextWidthPlayerFX(ObservableList<PlayerFX> items,
                                                        Function<PlayerFX, ?> extractor) {
        double maxTextWidth = 30.0; // default 30 in case no value

        for (PlayerFX player : items) {
            Object value = extractor.apply(player);
            String cellValue;

            if (value == null) {
                continue;
            }

            if (value instanceof ObservableSet<?>) {
                cellValue = ((ObservableSet<?>) value).stream()
                        .map(Object::toString)
                        .collect(Collectors.joining(", "));
            } else {
                cellValue = value.toString();
            }

            Text text = new Text(cellValue);
            double cellWidth = text.getLayoutBounds().getWidth();

            if (cellWidth > maxTextWidth) {
                maxTextWidth = cellWidth;
            }
        }
        return maxTextWidth + 10; // Extra Padding
    }

    private static final int PAGE_SIZE = 100;

    private static void addScrollListener(TableView<PlayerFX> tableView, ObservableList<PlayerFX> allData) {
        Label loadingPlaceholder = new Label("Loading…");
        tableView.setOnScroll(event -> {
            if (event.getDeltaY() < 0) {
                int currentSize = tableView.getItems().size();
                if (currentSize < allData.size()) {
                    Node previousPlaceholder = tableView.getPlaceholder();
                    tableView.setPlaceholder(loadingPlaceholder);
                    int nextPageEnd = Math.min(currentSize + PAGE_SIZE, allData.size());
                    tableView.getItems().addAll(allData.subList(currentSize, nextPageEnd));
                    tableView.setPlaceholder(previousPlaceholder);
                }
            }
        });
    }


    /**
     * @param platformService      The platform service for dependencies
     * @param tableView            The table view to be populated
     * @param allData              The full list of data to be put in the tableView
     * @param onAddBan             If not null, shows a ban button which triggers this consumer
     * @param onForceRename        If not null, shows a force rename button which triggers this consumer
     * @param communicationService Communication service for interactions
     */
    public static void buildUserTableView(PlatformService platformService, TableView<PlayerFX> tableView, ObservableList<PlayerFX> allData,
                                          Consumer<PlayerFX> onAddBan, Consumer<PlayerFX> onForceRename, boolean showUidData,
                                          FafApiCommunicationService communicationService, @Nullable UserService userService, @Nullable UiService uiService,
                                          @Nullable StringProperty highlightTerm) {
        if ("buildModerationReportTableView".equals(tableView.getId())) {
            addScrollListener(tableView, allData);
            tableView.setItems(FXCollections.observableArrayList());
            int initialEnd = Math.min(PAGE_SIZE, allData.size());
            tableView.getItems().addAll(allData.subList(0, initialEnd));
        } else {
            tableView.setItems(allData);
        }

        HashMap<TableColumn<PlayerFX, ?>, Function<PlayerFX, ?>> extractors = new HashMap<>();

        TableColumn<PlayerFX, PlayerFX> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(param.getValue()));
        idColumn.setCellFactory(tableColumn -> ViewHelper.playerFXCellFactory(tableColumn, PlayerFX::getId));
        idColumn.setComparator(Comparator.comparingInt(o -> Integer.parseInt(o.getId())));
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, PlayerFX::getId);
        idColumn.prefWidthProperty().bind(Bindings.createDoubleBinding(() ->
                calculateMaxTextWidthPlayerFX(tableView.getItems(), PlayerFX::getId), tableView.getItems()));

        TableColumn<PlayerFX, String> nameColumn = new TableColumn<>("Name");
        nameColumn.setCellValueFactory(o -> o.getValue().loginProperty());

        nameColumn.setCellFactory(column -> {
            TableCell<PlayerFX, String> cell = new TableCell<>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    if (!empty && getTableRow() != null && getTableRow().getItem() != null) {
                        PlayerFX player = getTableRow().getItem();
                        String color = getBanColor(player);
                        setStyle(color);
                    }
                    setText(item);
                }
            };
            if (userService != null) {
                installNoteTooltipAndMenu(cell, () -> {
                    TableRow<PlayerFX> row = cell.getTableRow();
                    PlayerFX player = row != null ? row.getItem() : null;
                    return player != null ? List.of(player) : Collections.emptyList();
                }, userService, uiService);
            }
            return cell;
        });

        nameColumn.prefWidthProperty().bind(Bindings.createDoubleBinding(() ->
                calculateMaxTextWidthPlayerFX(tableView.getItems(), PlayerFX::getLogin), tableView.getItems()));
        tableView.getColumns().add(nameColumn);
        extractors.put(nameColumn, PlayerFX::getLogin);

        TableColumn<PlayerFX, String> emailColumn = new TableColumn<>("Email");
        emailColumn.setCellValueFactory(o -> o.getValue().emailProperty());
        emailColumn.prefWidthProperty().bind(Bindings.createDoubleBinding(() ->
                        calculateMaxTextWidthPlayerFX(tableView.getItems(), PlayerFX::getEmail),
                tableView.getItems()));

        tableView.getColumns().add(emailColumn);
        extractors.put(emailColumn, PlayerFX::getEmail);

        TableColumn<PlayerFX, OffsetDateTime> createTimeColumn = new TableColumn<>("Registration Date");
        createTimeColumn.setCellFactory(offsetDateTimeCellFactory(DT_DATETIME));

        createTimeColumn.setCellValueFactory(o -> o.getValue().createTimeProperty());
        createTimeColumn.prefWidthProperty().bind(Bindings.createDoubleBinding(() ->
                calculateMaxTextWidthPlayerFX(tableView.getItems(), PlayerFX::getCreateTime), tableView.getItems()));
        tableView.getColumns().add(createTimeColumn);

        TableColumn<PlayerFX, OffsetDateTime> lastLoginColumn = new TableColumn<>("Last Login");
        lastLoginColumn.setCellValueFactory(o -> o.getValue().lastLoginProperty());

        lastLoginColumn.prefWidthProperty().bind(Bindings.createDoubleBinding(() ->
                calculateMaxTextWidthPlayerFX(tableView.getItems(), PlayerFX::getLastLogin), tableView.getItems()));

        lastLoginColumn.setCellFactory(offsetDateTimeCellFactory(DT_DATETIME));
        tableView.getColumns().add(lastLoginColumn);

        {
            {
                if (showUidData) {
                    DateTimeFormatter uidDateFmt = DT_UID;

                    // Shared sort order for in-cell UID lines; both columns use the same instance
                    // so line N in "UID Created" always matches line N in "UID Last Used".
                    // Default: descending by updateTime (newest UID Last Used first).
                    Comparator<UniqueIdAssignmentFx> defaultUidSort = Comparator.comparing(
                            UniqueIdAssignmentFx::getUpdateTime,
                            Comparator.nullsLast(Comparator.naturalOrder())).reversed();
                    var uidSortOrder = new SimpleObjectProperty<Comparator<UniqueIdAssignmentFx>>(defaultUidSort);

                    TableColumn<PlayerFX, String> uidCreatedAt = new TableColumn<>("UID Created");
                    uidCreatedAt.setCellValueFactory(o -> Bindings.createStringBinding(() -> {
                        List<UniqueIdAssignmentFx> list = new ArrayList<>(o.getValue().getUniqueIdAssignments());
                        if (uidSortOrder.get() != null) list.sort(uidSortOrder.get());
                        return list.stream()
                                .map(a -> a.getCreateTime() != null ? uidDateFmt.format(a.getCreateTime()) : "?")
                                .collect(Collectors.joining("\n"));
                    }, o.getValue().getUniqueIdAssignments(), uidSortOrder));
                    uidCreatedAt.setCellFactory(uidHighlightCellFactory(highlightTerm));
                    uidCreatedAt.setMinWidth(40);
                    tableView.getColumns().add(uidCreatedAt);
                    extractors.put(uidCreatedAt, playerFX -> {
                        List<UniqueIdAssignmentFx> list = new ArrayList<>(playerFX.getUniqueIdAssignments());
                        if (uidSortOrder.get() != null) list.sort(uidSortOrder.get());
                        return list.stream()
                                .map(a -> a.getCreateTime() != null ? uidDateFmt.format(a.getCreateTime()) : "?")
                                .collect(Collectors.toList());
                    });

                    TableColumn<PlayerFX, String> uidLastUsedAt = new TableColumn<>("UID Last Used");
                    uidLastUsedAt.setCellValueFactory(o -> Bindings.createStringBinding(() -> {
                        List<UniqueIdAssignmentFx> list = new ArrayList<>(o.getValue().getUniqueIdAssignments());
                        if (uidSortOrder.get() != null) list.sort(uidSortOrder.get());
                        return list.stream()
                                .map(a -> a.getUpdateTime() != null ? uidDateFmt.format(a.getUpdateTime()) : "?")
                                .collect(Collectors.joining("\n"));
                    }, o.getValue().getUniqueIdAssignments(), uidSortOrder));
                    uidLastUsedAt.setCellFactory(uidHighlightCellFactory(highlightTerm));
                    uidLastUsedAt.setMinWidth(40);
                    tableView.getColumns().add(uidLastUsedAt);
                    extractors.put(uidLastUsedAt, playerFX -> {
                        List<UniqueIdAssignmentFx> list = new ArrayList<>(playerFX.getUniqueIdAssignments());
                        if (uidSortOrder.get() != null) list.sort(uidSortOrder.get());
                        return list.stream()
                                .map(a -> a.getUpdateTime() != null ? uidDateFmt.format(a.getUpdateTime()) : "?")
                                .collect(Collectors.toList());
                    });

                    TableColumn<PlayerFX, String> accountLinkColumn = new TableColumn<>("Account Link");
                    accountLinkColumn.setCellValueFactory(o -> Bindings.createStringBinding(() ->
                                    o.getValue().getAccountLinks().stream().map(accountLink -> "%s - %s".formatted(accountLink.getServiceType(), accountLink.getServiceId()))
                                            .collect(Collectors.joining("\n")),
                            o.getValue().getUniqueIdAssignments()));
                    accountLinkColumn.prefWidthProperty().bind(Bindings.createDoubleBinding(() ->
                                    calculateMaxTextWidthPlayerFX(tableView.getItems(), player ->
                                            player.getAccountLinks().stream()
                                                    .map(accountLink ->
                                                            "%s - %s".formatted(accountLink.getServiceType(), accountLink.getServiceId()))
                                                    .max(Comparator.comparingInt(String::length))
                                                    .orElse("")),
                            tableView.getItems()));
                    accountLinkColumn.setMinWidth(40);
                    tableView.getColumns().add(accountLinkColumn);
                    extractors.put(accountLinkColumn, playerFX -> playerFX.getAccountLinks().stream().map(AccountLinkFx::getServiceId).collect(Collectors.toList()));

                    TableColumn<PlayerFX, String> ipColumn = new TableColumn<>("IP Address");
                    ipColumn.setCellValueFactory(o -> o.getValue().recentIpAddressProperty());
                    ipColumn.prefWidthProperty().bind(Bindings.createDoubleBinding(() ->
                            calculateMaxTextWidthPlayerFX(tableView.getItems(), PlayerFX::getRecentIpAddress), tableView.getItems()));
                    ipColumn.setMinWidth(40);
                    tableView.getColumns().add(ipColumn);
                    extractors.put(ipColumn, PlayerFX::getRecentIpAddress);

                    TableColumn<PlayerFX, String> userAgentColumn = new TableColumn<>("User Agent");
                    userAgentColumn.setCellValueFactory(o -> o.getValue().userAgentProperty());

                    userAgentColumn.prefWidthProperty().bind(Bindings.createDoubleBinding(() ->
                            calculateMaxTextWidthPlayerFX(tableView.getItems(), PlayerFX::getUserAgent), tableView.getItems()));
                    userAgentColumn.setMinWidth(40);
                    tableView.getColumns().add(userAgentColumn);
                    extractors.put(userAgentColumn, PlayerFX::getUserAgent);


                    addUidStringColumn(tableView, extractors, "Hash",        40,  a -> a.getUniqueId().getHash(),               uidSortOrder, highlightTerm);
                    addUidStringColumn(tableView, extractors, "UUID",        40,  a -> a.getUniqueId().getUuid(),               uidSortOrder, highlightTerm);
                    addUidStringColumn(tableView, extractors, "Memory S/N",  40,  a -> a.getUniqueId().getMemorySerialNumber(), uidSortOrder, highlightTerm);
                    addUidStringColumn(tableView, extractors, "Device ID",   40,  a -> a.getUniqueId().getDeviceId(),           uidSortOrder, highlightTerm);
                    addUidStringColumn(tableView, extractors, "Manufacturer",40,  a -> a.getUniqueId().getManufacturer(),       uidSortOrder, highlightTerm);
                    addUidStringColumn(tableView, extractors, "CPU Name",    40,  a -> a.getUniqueId().getName(),               uidSortOrder, highlightTerm);
                    addUidStringColumn(tableView, extractors, "Processor Id",40,  a -> a.getUniqueId().getProcessorId(),        uidSortOrder, highlightTerm);
                    addUidStringColumn(tableView, extractors, "S/N",         200, a -> a.getUniqueId().getSerialNumber(),       uidSortOrder, highlightTerm);
                    addUidStringColumn(tableView, extractors, "Volume S/N",  40,  a -> a.getUniqueId().getVolumeSerialNumber(), uidSortOrder, highlightTerm);

                    // Clicking "UID Created" or "UID Last Used" sorts lines within each cell.
                    // Both columns share uidSortOrder, so line N always stays paired across both.
                    // Clicking any other column header sorts the rows normally.
                    tableView.setSortPolicy(tv -> {
                        Optional<TableColumn<PlayerFX, ?>> uidColOpt = tv.getSortOrder().stream()
                                .filter(c -> c == uidCreatedAt || c == uidLastUsedAt)
                                .findFirst();
                        if (uidColOpt.isPresent()) {
                            TableColumn<PlayerFX, ?> col = uidColOpt.get();
                            boolean asc = col.getSortType() == TableColumn.SortType.ASCENDING;
                            Comparator<UniqueIdAssignmentFx> base = Comparator.comparing(
                                    col == uidCreatedAt
                                            ? UniqueIdAssignmentFx::getCreateTime
                                            : UniqueIdAssignmentFx::getUpdateTime,
                                    Comparator.nullsLast(Comparator.naturalOrder()));
                            uidSortOrder.set(asc ? base : base.reversed());
                            return true;
                        }
                        uidSortOrder.set(defaultUidSort);
                        if (tv.getComparator() != null) {
                            FXCollections.sort(tv.getItems(), tv.getComparator());
                        }
                        return true;
                    });
                }

                if (highlightTerm != null) {
                    highlightTerm.addListener((obs, old, nv) -> tableView.refresh());
                }
            }

            if (onAddBan != null) {
                TableColumn<PlayerFX, PlayerFX> banOptionColumn = new TableColumn<>("Ban");
                banOptionColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(param.getValue()));
                banOptionColumn.setCellFactory(param -> new TableCell<>() {

                    @Override
                    protected void updateItem(PlayerFX item, boolean empty) {
                        super.updateItem(item, empty);
                        if (!empty) {
                            if (!item.isBannedGlobally()) {
                                Button button = new Button("Add ban");
                                button.setOnMouseClicked(event -> onAddBan.accept(item));
                                setGraphic(button);
                                return;
                            }
                        }
                        setGraphic(null);
                    }
                });
                tableView.getColumns().add(banOptionColumn);
            }
        }

        // Right-Click Context Menu
        ContextMenu contextMenu = applyCopyContextMenus(tableView, extractors);
        MenuItem steamLookupMenuItem = new MenuItem("Lookup SteamID");
        steamLookupMenuItem.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            PlayerFX selectedPlayer = tableView.getSelectionModel().getSelectedItem();
            return selectedPlayer == null || selectedPlayer.getAccountLinks() == null;
        }, tableView.getSelectionModel().selectedItemProperty()));
        steamLookupMenuItem.setOnAction(action -> {
            PlayerFX playerFX = tableView.getSelectionModel().getSelectedItem();
            playerFX.getAccountLinks().stream().filter(accountLink -> accountLink.getServiceType().equals(LinkedServiceType.STEAM)).findFirst().ifPresent(accountLink ->
                    platformService.showDocument("https://steamcommunity.com/profiles/" + accountLink.getServiceId())
            );
        });

        MenuItem menuItemAddToSmurfManagement = new MenuItem("Add to Smurf Management");
        menuItemAddToSmurfManagement.setOnAction(action -> {
            for (PlayerFX playerFX : tableView.getSelectionModel().getSelectedItems()) {
                saveUserToJsonFile(playerFX, SmurfManagementController.SMURF_MANAGEMENT_USERS_JSON_PATH, "Manually added via right-click");
            }
        });

        MenuItem gogLookupMenuItem = new MenuItem("Lookup GogID");
        gogLookupMenuItem.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            PlayerFX selectedPlayer = tableView.getSelectionModel().getSelectedItem();
            return selectedPlayer == null || selectedPlayer.getAccountLinks() == null;
        }, tableView.getSelectionModel().selectedItemProperty()));
        gogLookupMenuItem.setOnAction(action -> {
            PlayerFX playerFX = tableView.getSelectionModel().getSelectedItem();
            playerFX.getAccountLinks().stream().filter(accountLink -> accountLink.getServiceType().equals(LinkedServiceType.GOG)).findFirst().ifPresent(accountLink ->
                    platformService.showDocument("https://www.gog.com/u/" + accountLink.getServiceId())
            );
        });

        contextMenu.getItems().add(steamLookupMenuItem);

        if (communicationService.hasPermission(ROLE_ADMIN_ACCOUNT_NAME_CHANGE)) {
            MenuItem forceRenameMenuItem = new MenuItem("Rename");
            forceRenameMenuItem.setOnAction(action -> {
                PlayerFX playerFX = tableView.getSelectionModel().getSelectedItem();
                onForceRename.accept(playerFX);
            });
            contextMenu.getItems().add(forceRenameMenuItem);
            contextMenu.getItems().add(gogLookupMenuItem);
        }

        contextMenu.getItems().add(menuItemAddToSmurfManagement);
    }

    static ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS) // Ensures ISO-8601 format
            .enable(SerializationFeature.INDENT_OUTPUT); // Pretty-print JSON

    private static List<UserDataController> readUsersFromJsonFile(Path jsonFilePath) {
        if (!Files.exists(jsonFilePath)) {
            try {
                Files.createDirectories(jsonFilePath.getParent());
                Files.createFile(jsonFilePath.toAbsolutePath());
                objectMapper.writeValue(jsonFilePath.toFile(), new ArrayList<>());
            } catch (IOException e) {
                log.error("Error creating JSON file: {}", jsonFilePath, e);
            }
        }

        try {
            if (Files.size(jsonFilePath) == 0) {
                log.warn("The JSON file is empty: {}", jsonFilePath);
                return new ArrayList<>();
            }

            return objectMapper.readValue(jsonFilePath.toFile(), new TypeReference<List<UserDataController>>() {});
        } catch (IOException e) {
            log.error("Error reading JSON file: {}", jsonFilePath, e);
        }
        return new ArrayList<>();
    }

    public static UserDataController buildUserDataFromPlayer(PlayerFX playerFX, String sourceEvent) {
        Instant now = Instant.now();
        String timestamp = now.toString();

        UserDataController user = new UserDataController();

        // --- User Info ---
        UserDataController.UserInfo userInfo = new UserDataController.UserInfo();
        userInfo.setUserId(playerFX.getId());
        userInfo.setUserName(playerFX.getLogin());
        userInfo.setAddedOn(timestamp);
        userInfo.setLastEdit("Never");

        // Email
        List<UserDataController.EmailEntry> emailList = new ArrayList<>();
        if (playerFX.getEmail() != null) {
            UserDataController.EmailEntry email = new UserDataController.EmailEntry();
            email.setEmail(playerFX.getEmail());
            email.setAddedOn(timestamp);
            emailList.add(email);
        }
        userInfo.setEmail(emailList);

        // User agent
        List<UserDataController.UserAgentEntry> userAgentList = new ArrayList<>();
        if (playerFX.getUserAgent() != null) {
            UserDataController.UserAgentEntry ua = new UserDataController.UserAgentEntry();
            ua.setUserAgent(playerFX.getUserAgent());
            ua.setAddedOn(timestamp);
            userAgentList.add(ua);
        }
        userInfo.setUserAgent(userAgentList);

        // Bans
        List<UserDataController.BanInfo> banList = new ArrayList<>();
        for (BanInfoFX item : playerFX.getBans()) {
            UserDataController.BanInfo ban = new UserDataController.BanInfo();
            ban.setBanId(item.getId());
            ban.setBanStatus(SafeAccess.getOrNull(item.getBanStatus(), Object::toString));
            ban.setBanExpiresAt(SafeAccess.getOrNull(item.getExpiresAt(), Object::toString));
            ban.setBanDuration(SafeAccess.getOrNull(item.getDuration(), Object::toString));
            ban.setBanCreatedAt(SafeAccess.getOrNull(item.getCreateTime(), Object::toString));
            ban.setBanReason(item.getReason());
            ban.setBanAuthor(SafeAccess.getOrNull(item.getAuthor().getRepresentation(), Object::toString));
            ban.setBanRevocationReason(item.getRevokeReason());
            ban.setBanRevocationAuthor(SafeAccess.getOrNull(item.getRevokeAuthor(), PlayerFX::getRepresentation));
            ban.setBanRevocationAt(SafeAccess.getOrNull(item.getRevokeTime(), Object::toString));
            banList.add(ban);
        }
        userInfo.setBans(banList);

        // --- Account history ---
        UserDataController.AccountHistory accountHistory = new UserDataController.AccountHistory();
        accountHistory.setPreviousNames(playerFX.getNames().stream()
                .map(NameRecordFX::getName)
                .toList());

        // History
        List<UserDataController.HistoryEntry> historyList = new ArrayList<>();
        UserDataController.HistoryEntry historyEntry = new UserDataController.HistoryEntry();
        historyEntry.setAction("User Added");
        historyEntry.setTimestamp(timestamp);
        historyEntry.setDescription(sourceEvent);
        historyList.add(historyEntry);
        accountHistory.setHistory(historyList);

        // Logins
        List<UserDataController.LoginEntry> loginList = new ArrayList<>();
        UserDataController.LoginEntry login = new UserDataController.LoginEntry();
        login.setIp(playerFX.getRecentIpAddress());
        login.setAddedOn(String.valueOf(playerFX.getLastLogin()));
        loginList.add(login);
        accountHistory.setLastLogins(loginList);

        user.setAccountHistory(accountHistory);

        // --- Hardware info ---
        UserDataController.HardwareInfo hardware = new UserDataController.HardwareInfo();

        // IP
        List<UserDataController.IpAddressEntry> ipList = new ArrayList<>();
        if (playerFX.getRecentIpAddress() != null) {
            UserDataController.IpAddressEntry ip = new UserDataController.IpAddressEntry();
            ip.setIp(playerFX.getRecentIpAddress());
            ip.setAddedOn(timestamp);
            ipList.add(ip);
        }
        hardware.setIpAddresses(ipList);

        // Unique IDs
        List<UserDataController.UuidEntry> uuidList = new ArrayList<>();
        List<UserDataController.DeviceIdEntry> deviceIdList = new ArrayList<>();
        List<UserDataController.SerialNumberEntry> serialList = new ArrayList<>();
        List<UserDataController.ProcessorIdEntry> processorList = new ArrayList<>();
        List<UserDataController.CpuNameEntry> cpuList = new ArrayList<>();
        List<UserDataController.BiosVersionEntry> biosList = new ArrayList<>();
        List<UserDataController.ManufacturerEntry> manufacturerList = new ArrayList<>();
        List<UserDataController.HashEntry> hashList = new ArrayList<>();
        List<UserDataController.MemorySerialNumberEntry> memoryList = new ArrayList<>();
        List<UserDataController.VolumeSerialNumberEntry> volumeList = new ArrayList<>();

        for (UniqueIdAssignmentFx item : playerFX.getUniqueIdAssignments()) {
            UniqueIdFx uid = item.getUniqueId();
            addIfNonEmpty(uid.getUuid(),               timestamp, uuidList,       UserDataController.UuidEntry::new);
            addIfNonEmpty(uid.getDeviceId(),            timestamp, deviceIdList,   UserDataController.DeviceIdEntry::new);
            addIfNonEmpty(uid.getSerialNumber(),        timestamp, serialList,     UserDataController.SerialNumberEntry::new);
            addIfNonEmpty(uid.getProcessorId(),         timestamp, processorList,  UserDataController.ProcessorIdEntry::new);
            addIfNonEmpty(uid.getName(),                timestamp, cpuList,        UserDataController.CpuNameEntry::new);
            addIfNonEmpty(uid.getSMBIOSBIOSVersion(),   timestamp, biosList,       UserDataController.BiosVersionEntry::new);
            addIfNonEmpty(uid.getManufacturer(),        timestamp, manufacturerList, UserDataController.ManufacturerEntry::new);
            addIfNonEmpty(uid.getHash(),                timestamp, hashList,       UserDataController.HashEntry::new);
            addIfNonEmpty(uid.getMemorySerialNumber(),  timestamp, memoryList,     UserDataController.MemorySerialNumberEntry::new);
            addIfNonEmpty(uid.getVolumeSerialNumber(),  timestamp, volumeList,     UserDataController.VolumeSerialNumberEntry::new);
        }

        hardware.setUuidEntries(uuidList);
        hardware.setDeviceIdEntries(deviceIdList);
        hardware.setSerialNumberEntries(serialList);
        hardware.setProcessorIdEntries(processorList);
        hardware.setCpuNameEntries(cpuList);
        hardware.setBiosVersionEntries(biosList);
        hardware.setManufacturerEntries(manufacturerList);
        hardware.setHashEntries(hashList);
        hardware.setMemorySerialNumberEntries(memoryList);
        hardware.setVolumeSerialNumberEntries(volumeList);

        user.setHardwareInfo(hardware);

        // --- Linked accounts ---
        for (AccountLinkFx item : playerFX.getAccountLinks()) {
            if (item.getServiceType() != null && item.getServiceId() != null && !item.getServiceId().isEmpty()) {
                userInfo.setLinkedAccount(item.getServiceType() + ":" + item.getServiceId());
            }
        }

        user.setUserInfo(userInfo);
        return user;
    }

    /**
     * Adds a value to a list only if an entry with the same key does not already exist.
     *
     * @param list         the list to add the value to
     * @param value        the value to add
     * @param keyExtractor a function that extracts the property used to determine uniqueness
     * @param <T>          the type of elements in the list
     * @param <K>          the type of the key used for uniqueness comparison
     * @return true if the value was added, false if it was already present
     */
    private static <T, K> boolean appendIfMissing(List<T> list, T value, Function<T, K> keyExtractor) {
        if (value == null) return false;

        // Extract the key from the value to compare against existing entries
        K key = keyExtractor.apply(value);

        boolean exists = list.stream().anyMatch(e -> Objects.equals(keyExtractor.apply(e), key));

        if (!exists) {
            list.add(value);
            return true;
        }

        return false;
    }

    private static <T> Callback<TableColumn<T, OffsetDateTime>, TableCell<T, OffsetDateTime>> offsetDateTimeCellFactory(DateTimeFormatter fmt) {
        return col -> new TableCell<>() {
            @Override
            protected void updateItem(OffsetDateTime item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : fmt.format(item));
            }
        };
    }

    static String formatBanExpiresAt(OffsetDateTime expiresAt) {
        if (expiresAt == null) {
            return "Permanent";
        }

        OffsetDateTime now = OffsetDateTime.now(expiresAt.getOffset());
        Duration delta = Duration.between(now, expiresAt);
        boolean expired = delta.isNegative();
        Duration absoluteDelta = delta.abs();

        String relativeTime = formatCompactDuration(absoluteDelta);
        String relativeText = expired ? "expired " + relativeTime + " ago" : "in " + relativeTime;
        return "%s (%s)".formatted(DT_DATETIME.format(expiresAt.atZoneSameInstant(ZoneId.systemDefault())), relativeText);
    }

    public static String formatCompactDuration(Duration duration) {
        long days = duration.toDays();
        int hours = duration.toHoursPart();
        int minutes = duration.toMinutesPart();

        if (days >= 365) {
            long years = days / 365;
            long months = days % 365 / 30;
            return months > 0 ? "%sy %sm".formatted(years, months) : "%sy".formatted(years);
        }
        if (days >= 30) {
            long months = days / 30;
            long remainingDays = days % 30;
            return remainingDays > 0 ? "%sm %sd".formatted(months, remainingDays) : "%sm".formatted(months);
        }
        if (days > 0) {
            return hours > 0 ? "%sd %sh".formatted(days, hours) : "%sd".formatted(days);
        }
        if (hours > 0) {
            return minutes > 0 ? "%sh %sm".formatted(hours, minutes) : "%sh".formatted(hours);
        }
        return "%sm".formatted(Math.max(1, minutes));
    }

    private static String formatAge(OffsetDateTime createdAt) {
        if (createdAt == null) {
            return "";
        }

        LocalDate createdDate = createdAt.atZoneSameInstant(ZoneId.systemDefault()).toLocalDate();
        LocalDate today = LocalDate.now();
        if (createdDate.isAfter(today)) {
            return "0d";
        }

        Period period = Period.between(createdDate, today);
        List<String> parts = new ArrayList<>(3);
        if (period.getYears() > 0) {
            parts.add(period.getYears() + "y");
        }
        if (period.getMonths() > 0) {
            parts.add(period.getMonths() + "mo");
        }
        if (period.getDays() > 0 || parts.isEmpty()) {
            parts.add(period.getDays() + "d");
        }
        return String.join(" ", parts);
    }

    private static TableColumn<PlayerFX, String> addUidStringColumn(
            TableView<PlayerFX> tableView,
            HashMap<TableColumn<PlayerFX, ?>, Function<PlayerFX, ?>> extractors,
            String title,
            double minWidth,
            Function<UniqueIdAssignmentFx, String> fieldGetter,
            SimpleObjectProperty<Comparator<UniqueIdAssignmentFx>> uidSortOrder,
            @Nullable StringProperty highlightTerm) {
        TableColumn<PlayerFX, String> col = new TableColumn<>(title);
        col.setCellValueFactory(o -> Bindings.createStringBinding(() -> {
            List<UniqueIdAssignmentFx> list = new ArrayList<>(o.getValue().getUniqueIdAssignments());
            if (uidSortOrder.get() != null) list.sort(uidSortOrder.get());
            return list.stream().map(fieldGetter).collect(Collectors.joining("\n"));
        }, o.getValue().getUniqueIdAssignments(), uidSortOrder));
        col.setCellFactory(uidHighlightCellFactory(highlightTerm));
        col.setMinWidth(minWidth);
        tableView.getColumns().add(col);
        extractors.put(col, playerFX -> {
            List<UniqueIdAssignmentFx> list = new ArrayList<>(playerFX.getUniqueIdAssignments());
            if (uidSortOrder.get() != null) list.sort(uidSortOrder.get());
            return list.stream().map(fieldGetter).collect(Collectors.toList());
        });
        return col;
    }

    private static <E> void addIfNonEmpty(String value, String timestamp, List<E> list, BiFunction<String, String, E> creator) {
        if (value != null && !value.isEmpty()) {
            list.add(creator.apply(value, timestamp));
        }
    }

    private static Callback<TableColumn<PlayerFX, String>, TableCell<PlayerFX, String>> uidHighlightCellFactory(
            @Nullable StringProperty highlightTerm) {
        return col -> new TableCell<>() {
            private final VBox vbox = new VBox();

            {
                setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                setGraphicTextGap(0);
                vbox.setSpacing(0);
                vbox.setFillWidth(false);
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                vbox.getChildren().clear();
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                String term = highlightTerm != null ? highlightTerm.get() : null;
                for (String line : item.split("\n", -1)) {
                    vbox.getChildren().add(buildRow(line, term));
                }
                setText(null);
                setGraphic(vbox);
            }

            private HBox buildRow(String line, @Nullable String term) {
                HBox row = new HBox();
                row.setAlignment(Pos.BASELINE_LEFT);

                if (term == null || term.isBlank() || !line.contains(term)) {
                    row.getChildren().add(plainText(line));
                    return row;
                }
                int start = 0;
                int idx;
                while ((idx = line.indexOf(term, start)) >= 0) {
                    if (idx > start) {
                        row.getChildren().add(plainText(line.substring(start, idx)));
                    }
                    row.getChildren().add(highlightText(line.substring(idx, idx + term.length())));
                    start = idx + term.length();
                }
                if (start < line.length()) {
                    row.getChildren().add(plainText(line.substring(start)));
                }
                return row;
            }

            private Text plainText(String text) {
                Text t = new Text(text);
                t.fontProperty().bind(fontProperty());
                t.fillProperty().bind(textFillProperty());
                return t;
            }

            private Text highlightText(String text) {
                Text t = new Text(text);
                t.fontProperty().bind(fontProperty());
                t.setStyle("-fx-fill: #ff8c00;");
                return t;
            }
        };
    }

    /**
     * Saves or updates a user's data in a JSON file.
     *
     * @param playerFX    The PlayerFX object containing the player data to be saved or updated.
     * @param pathJson    The path to the JSON file where user data is stored.
     * @param sourceEvent The event or action that triggered saving or updating the user.
     */
    public static void saveUserToJsonFile(PlayerFX playerFX, Path pathJson, String sourceEvent) {
        try {
            // Shared with SmurfManagementController's edit/remove paths and applyBulkPlayerUpdates below:
            // several bulk-check worker threads (and the UI thread) can hit this file at once, so serialize
            // the whole read-modify-write.
            synchronized (com.faforever.moderatorclient.ui.main_window.SmurfManagementController.SMURF_MANAGEMENT_JSON_LOCK) {
                List<UserDataController> jsonUsers = readOrEmpty(pathJson);

                Optional<UserDataController> existingUserOpt = jsonUsers.stream()
                        .filter(u -> u.getUserInfo().getUserId().equals(playerFX.getId()))
                        .findFirst();

                if (existingUserOpt.isPresent()) {
                    applyPlayerUpdate(existingUserOpt.get(), playerFX, sourceEvent);
                } else {
                    jsonUsers.add(applyPlayerUpdate(null, playerFX, sourceEvent));
                }

                writeUsersToJsonFile(jsonUsers, pathJson);
            }

            // Reload JSON and refresh table
            smurfManagementController.loadSmurfManagementUsers();
            smurfManagementController.createSmurfManagementTable();

        } catch (IOException e) {
            log.error(e.getMessage(), e);
        }
    }

    /**
     * Applies a single player's fresh data (IPs/emails/UUIDs/last-login, with history entries for anything
     * new) onto {@code existingUser}, or builds a brand-new entry via {@link #buildUserDataFromPlayer} if
     * {@code existingUser} is null. Pure in-memory mutation — no file I/O, so it's safe to call from many
     * threads at once as long as each thread only ever touches its own {@code existingUser} instance.
     */
    public static UserDataController applyPlayerUpdate(UserDataController existingUser, PlayerFX playerFX, String sourceEvent) {
        if (existingUser == null) {
            return buildUserDataFromPlayer(playerFX, sourceEvent);
        }

        String timestamp = Instant.now().toString();
        boolean updated = false;

        if (existingUser.getHardwareInfo() == null) {
            existingUser.setHardwareInfo(new UserDataController.HardwareInfo());
        }
        if (existingUser.getAccountHistory() == null) {
            existingUser.setAccountHistory(new UserDataController.AccountHistory());
        }
        if (existingUser.getAccountHistory().getHistory() == null) {
            existingUser.getAccountHistory().setHistory(new ArrayList<>());
        }
        if (existingUser.getUserInfo() != null && existingUser.getUserInfo().getEmail() == null) {
            existingUser.getUserInfo().setEmail(new ArrayList<>());
        }

        // --- Update IPs ---
        String ip = playerFX.getRecentIpAddress();
        if (ip != null && !ip.isEmpty()) {
            boolean exists = existingUser.getHardwareInfo().getIpAddresses().stream()
                    .anyMatch(e -> e.getIp().equals(ip));
            if (!exists) {
                UserDataController.IpAddressEntry ipEntry = new UserDataController.IpAddressEntry();
                ipEntry.setIp(ip);
                ipEntry.setAddedOn(timestamp);
                existingUser.getHardwareInfo().getIpAddresses().add(ipEntry);

                existingUser.getAccountHistory().getHistory().add(
                        new UserDataController.HistoryEntry()
                                .setAction("New IP detected")
                                .setDescription(ip)
                                .setTimestamp(timestamp)
                );
                updated = true;
            }
        }

        // --- Update emails ---
        String email = playerFX.getEmail();
        if (email != null && !email.isEmpty() && existingUser.getUserInfo() != null) {
            boolean exists = existingUser.getUserInfo().getEmail().stream()
                    .anyMatch(e -> e.getEmail().equals(email));
            if (!exists) {
                UserDataController.EmailEntry emailEntry = new UserDataController.EmailEntry();
                emailEntry.setEmail(email);
                emailEntry.setAddedOn(timestamp);
                existingUser.getUserInfo().getEmail().add(emailEntry);

                existingUser.getAccountHistory().getHistory().add(
                        new UserDataController.HistoryEntry()
                                .setAction("New Email detected")
                                .setDescription(email)
                                .setTimestamp(timestamp)
                );
                updated = true;
            }
        }

        // --- Update hardware UUIDs ---
        if (playerFX.getUniqueIdAssignments() != null) {
            for (UniqueIdAssignmentFx item : playerFX.getUniqueIdAssignments()) {
                if (item.getUniqueId() == null || item.getUniqueId().getUuid() == null) {
                    continue;
                }
                String uuid = item.getUniqueId().getUuid();
                boolean exists = existingUser.getHardwareInfo().getUuidEntries().stream()
                        .anyMatch(e -> Objects.equals(e.getUuid(), uuid));
                if (!exists) {
                    UserDataController.UuidEntry uuidEntry = new UserDataController.UuidEntry();
                    uuidEntry.setUuid(uuid);
                    uuidEntry.setAddedOn(timestamp);
                    existingUser.getHardwareInfo().getUuidEntries().add(uuidEntry);

                    existingUser.getAccountHistory().getHistory().add(
                            new UserDataController.HistoryEntry()
                                    .setAction("New UUID detected")
                                    .setDescription(uuid)
                                    .setTimestamp(timestamp)
                    );
                    updated = true;
                }
            }
        }

        // --- Update last login: new entry when the IP changed, otherwise refresh the
        // timestamp on the latest entry so "Last Login" always reflects the newest login ---
        List<UserDataController.LoginEntry> lastLogins = existingUser.getAccountHistory().getLastLogins();
        if (lastLogins == null) {
            lastLogins = new ArrayList<>();
            existingUser.getAccountHistory().setLastLogins(lastLogins);
        }

        if (playerFX.getLastLogin() != null) {
            String lastLoginIp = lastLogins.isEmpty() ? null : lastLogins.get(lastLogins.size() - 1).getIp();
            String lastLoginTime = playerFX.getLastLogin().toString();

            if (!Objects.equals(lastLoginIp, ip)) {
                UserDataController.LoginEntry loginEntry = new UserDataController.LoginEntry();
                loginEntry.setIp(ip);
                loginEntry.setAddedOn(lastLoginTime);
                lastLogins.add(loginEntry);
                updated = true;
            } else {
                UserDataController.LoginEntry latestEntry = lastLogins.get(lastLogins.size() - 1);
                if (!Objects.equals(latestEntry.getAddedOn(), lastLoginTime)) {
                    latestEntry.setAddedOn(lastLoginTime);
                    updated = true;
                }
            }
        }

        // --- Update lastEdit timestamp only if new items were added ---
        if (updated) {
            existingUser.getUserInfo().setLastEdit(timestamp);
        }

        log.debug("Updated existing userID {}", existingUser.getUserInfo().getUserId());
        return existingUser;
    }

    /**
     * Bulk equivalent of {@link #saveUserToJsonFile}: applies every entry in {@code playersById} onto the
     * current on-disk state in a single read + write, instead of one read + write per user. Used by the
     * "Run Smurf Management" bulk check, whose parallel workers just collect results in memory
     * (see {@code UserManagementController.runBulkSmurfLookup}) and hand the whole batch here once all of
     * them are done. Still safe against a concurrent single-item edit/removal (e.g. a moderator editing a
     * comment mid-run) because it takes the same lock and re-reads the file fresh right before merging.
     */
    public static void applyBulkPlayerUpdates(java.util.Map<String, PlayerFX> playersById, Path pathJson, String sourceEvent) {
        if (playersById.isEmpty()) return;

        synchronized (com.faforever.moderatorclient.ui.main_window.SmurfManagementController.SMURF_MANAGEMENT_JSON_LOCK) {
            try {
                List<UserDataController> jsonUsers = readOrEmpty(pathJson);
                java.util.Map<String, UserDataController> byId = jsonUsers.stream()
                        .collect(Collectors.toMap(u -> u.getUserInfo().getUserId(), u -> u, (a, b) -> a));

                for (java.util.Map.Entry<String, PlayerFX> entry : playersById.entrySet()) {
                    UserDataController existingUser = byId.get(entry.getKey());
                    UserDataController updatedUser = applyPlayerUpdate(existingUser, entry.getValue(), sourceEvent);
                    if (existingUser == null) {
                        jsonUsers.add(updatedUser);
                    }
                }

                writeUsersToJsonFile(jsonUsers, pathJson);
            } catch (IOException e) {
                log.error("Failed bulk update of {}", pathJson, e);
                return;
            }
        }

        smurfManagementController.loadSmurfManagementUsers();
        smurfManagementController.createSmurfManagementTable();
    }

    private static final String[] NOTEPAD_PLUS_PLUS_ENV_CANDIDATES = {"ProgramFiles", "ProgramFiles(x86)"};

    /**
     * Resolves the Notepad++ executable from its standard install locations, or {@code null} if none exist.
     * Shared by {@code UserManagementController} (disables its "Open in N++" button when null) and
     * {@code ModerationReportController} (falls back to a bare "notepad++" PATH lookup when null).
     */
    public static Path resolveNotepadPlusPlusPath() {
        List<String> candidates = new ArrayList<>();
        for (String envVar : NOTEPAD_PLUS_PLUS_ENV_CANDIDATES) {
            String dir = System.getenv(envVar);
            if (dir != null && !dir.isBlank()) {
                candidates.add(Path.of(dir, "Notepad++", "notepad++.exe").toString());
            }
        }
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            candidates.add(Path.of(localAppData, "Programs", "Notepad++", "notepad++.exe").toString());
        }

        for (String candidate : candidates) {
            Path path = Path.of(candidate);
            if (Files.isRegularFile(path)) {
                return path;
            }
        }
        return null;
    }

    private static List<UserDataController> readOrEmpty(Path pathJson) {
        List<UserDataController> users = readUsersFromJsonFile(pathJson);
        return users == null ? new ArrayList<>() : users;
    }

    private static void writeUsersToJsonFile(List<UserDataController> users, Path pathJson) throws IOException {
        com.faforever.moderatorclient.ui.main_window.SmurfManagementController.writeUsersAtomically(objectMapper, pathJson, users);
    }

    // Utility class for safe property access on potentially null objects.
    public static class SafeAccess {
        /**
         * @param obj The object to access.
         * @param mapper A lambda expression to extract a nested property.
         * @param <T> Type of the input object.
         * @param <R> Type of the result.
         * @return The result of mapper.apply(obj), or null if obj is null or if a NullPointerException occurs.
         */
        public static <T, R> R getOrNull(T obj, Function<T, R> mapper) {
            try {
                return (obj != null) ? mapper.apply(obj) : null;
            } catch (NullPointerException e) {
                return null;
            }
        }
    }

    private static @NotNull List<java.util.Map<String, Object>> getList(PlayerFX playerFX, String currentTimestampFormatted) {
        java.util.Map<String, Object> lastLoginEntry = new HashMap<>();
        Instant lastLoginInstant = playerFX.getLastLogin().toInstant();
        String lastLoginFormatted = lastLoginInstant.toString();
        lastLoginEntry.put("lastLogin", lastLoginFormatted);
        lastLoginEntry.put("timestampInserted", currentTimestampFormatted);
        List<java.util.Map<String, Object>> loginList = new ArrayList<>();
        loginList.add(lastLoginEntry);
        return loginList;
    }

    public static void buildUserAvatarsTableView(TableView<AvatarAssignmentFX> tableView, ObservableList<AvatarAssignmentFX> data) {
        tableView.setItems(data);
        HashMap<TableColumn<AvatarAssignmentFX, ?>, Function<AvatarAssignmentFX, ?>> extractors = new HashMap<>();

        TableColumn<AvatarAssignmentFX, String> idColumn = new TableColumn<>("Assignment ID");
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setMinWidth(140);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, AvatarAssignmentFX::getId);

        TableColumn<AvatarAssignmentFX, String> avatarIdColumn = new TableColumn<>("Avatar ID");
        avatarIdColumn.setCellValueFactory(o -> o.getValue().avatarProperty().get().idProperty());
        avatarIdColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        avatarIdColumn.setMinWidth(50);
        tableView.getColumns().add(avatarIdColumn);
        extractors.put(avatarIdColumn, avatarAssignmentFX -> avatarAssignmentFX.getAvatar().getId());

        TableColumn<AvatarAssignmentFX, String> previewColumn = new TableColumn<>("Preview");
        previewColumn.setCellValueFactory(o -> o.getValue().avatarProperty().get().urlProperty());
        previewColumn.setCellFactory(param -> new UrlImageViewTableCell<>());
        previewColumn.setMinWidth(50);
        tableView.getColumns().add(previewColumn);
        extractors.put(previewColumn, avatarAssignmentFX -> avatarAssignmentFX.getAvatar().getUrl());

        TableColumn<AvatarAssignmentFX, String> tooltipColumn = new TableColumn<>("Tooltip");
        tooltipColumn.setCellValueFactory(o -> o.getValue().avatarProperty().get().tooltipProperty());
        tooltipColumn.setMinWidth(100);
        tableView.getColumns().add(tooltipColumn);
        extractors.put(tooltipColumn, avatarAssignmentFX -> avatarAssignmentFX.getAvatar().getTooltip());


        TableColumn<AvatarAssignmentFX, String> descriptionColumn = new TableColumn<>("Description");
        descriptionColumn.setCellValueFactory(o -> o.getValue().avatarProperty().get().descriptionProperty());
        descriptionColumn.setMinWidth(100);
        tableView.getColumns().add(descriptionColumn);
        extractors.put(descriptionColumn, avatarAssignmentFX -> avatarAssignmentFX.getAvatar().getDescription());

        TableColumn<AvatarAssignmentFX, Boolean> selectedColumn = new TableColumn<>("Selected");
        selectedColumn.setCellValueFactory(o -> o.getValue().selectedProperty());
        selectedColumn.setCellFactory(CheckBoxTableCell.forTableColumn(selectedColumn));
        selectedColumn.setMinWidth(50);
        tableView.getColumns().add(selectedColumn);

        TableColumn<AvatarAssignmentFX, OffsetDateTime> expiresAtColumn = new TableColumn<>("Expires At");
        expiresAtColumn.setCellValueFactory(o -> o.getValue().expiresAtProperty());
        expiresAtColumn.setMinWidth(180);
        tableView.getColumns().add(expiresAtColumn);
        extractors.put(tooltipColumn, AvatarAssignmentFX::getExpiresAt);

        applyCopyContextMenus(tableView, extractors);
    }

    public static void buildUserGroupsTableView(TableView<UserGroupFX> tableView, ObservableList<UserGroupFX> data) {
        tableView.setItems(data);
        HashMap<TableColumn<UserGroupFX, ?>, Function<UserGroupFX, ?>> extractors = new HashMap<>();

        TableColumn<UserGroupFX, String> idColumn = new TableColumn<>("ID");
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setMinWidth(50);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, UserGroupFX::getId);

        TableColumn<UserGroupFX, String> nameColumn = new TableColumn<>("Group Name");
        nameColumn.setCellValueFactory(o -> o.getValue().technicalNameProperty());
        nameColumn.setComparator(Comparator.naturalOrder());
        nameColumn.setMinWidth(150);
        tableView.getColumns().add(nameColumn);
        extractors.put(nameColumn, UserGroupFX::getTechnicalName);

        TableColumn<UserGroupFX, Boolean> publicColumn = new TableColumn<>("Public");
        publicColumn.setCellValueFactory(o -> o.getValue().public_Property());
        publicColumn.setComparator(Comparator.naturalOrder());
        publicColumn.setMinWidth(50);
        tableView.getColumns().add(publicColumn);
        extractors.put(publicColumn, UserGroupFX::getPublic_);

        applyCopyContextMenus(tableView, extractors);
    }

    public static void buildUserPermissionsTableView(TableView<GroupPermissionFX> tableView, ObservableList<GroupPermissionFX> data) {
        tableView.setItems(data);
        HashMap<TableColumn<GroupPermissionFX, ?>, Function<GroupPermissionFX, ?>> extractors = new HashMap<>();

        TableColumn<GroupPermissionFX, String> idColumn = new TableColumn<>("ID");
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setMinWidth(50);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, GroupPermissionFX::getId);

        TableColumn<GroupPermissionFX, String> nameColumn = new TableColumn<>("Permission Name");
        nameColumn.setCellValueFactory(o -> o.getValue().technicalNameProperty());
        nameColumn.setComparator(Comparator.naturalOrder());
        nameColumn.setMinWidth(150);
        tableView.getColumns().add(nameColumn);
        extractors.put(nameColumn, GroupPermissionFX::getTechnicalName);

        applyCopyContextMenus(tableView, extractors);
    }

    public static void buildSimpleUserTableView(TableView<PlayerFX> tableView, ObservableList<PlayerFX> data) {
        tableView.setItems(data);
        HashMap<TableColumn<PlayerFX, ?>, Function<PlayerFX, ?>> extractors = new HashMap<>();

        TableColumn<PlayerFX, PlayerFX> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(param.getValue()));
        idColumn.setCellFactory(tableColumn -> ViewHelper.playerFXCellFactory(tableColumn, PlayerFX::getId));
        idColumn.setComparator(Comparator.comparingInt(o -> Integer.parseInt(o.getId())));
        idColumn.setMinWidth(40);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, PlayerFX::getId);

        TableColumn<PlayerFX, String> nameColumn = new TableColumn<>("Name");
        nameColumn.setCellValueFactory(o -> o.getValue().loginProperty());
        nameColumn.setMinWidth(40);
        tableView.getColumns().add(nameColumn);
        extractors.put(nameColumn, PlayerFX::getLogin);

        applyCopyContextMenus(tableView, extractors);
    }

    public static void buildMapTableView(TableView<MapFX> tableView, ObservableList<MapFX> data) {
        tableView.setItems(data);
        HashMap<TableColumn<MapFX, ?>, Function<MapFX, ?>> extractors = new HashMap<>();

        TableColumn<MapFX, String> idColumn = new TableColumn<>("Map ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setMinWidth(100);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, MapFX::getId);

        TableColumn<MapFX, String> nameColumn = new TableColumn<>("Name");
        nameColumn.setCellValueFactory(o -> o.getValue().displayNameProperty());
        nameColumn.setMinWidth(200);
        tableView.getColumns().add(nameColumn);
        extractors.put(nameColumn, MapFX::getDisplayName);


        TableColumn<MapFX, PlayerFX> authorColumn = new TableColumn<>("Author");
        authorColumn.setCellValueFactory(o -> o.getValue().authorProperty());
        authorColumn.setCellFactory(o -> getPlayerFXTableCell());
        authorColumn.setMinWidth(200);
        tableView.getColumns().add(authorColumn);
        extractors.put(authorColumn, mapFX -> mapFX.getAuthor().getLogin());

        TableColumn<MapFX, Boolean> recommendColumn = new TableColumn<>("Recommended");
        recommendColumn.setCellValueFactory(o -> o.getValue().recommendedProperty());
        recommendColumn.setCellFactory(CheckBoxTableCell.forTableColumn(recommendColumn));
        recommendColumn.setMinWidth(100);
        tableView.getColumns().add(recommendColumn);

        TableColumn<MapFX, OffsetDateTime> createTimeColumn = new TableColumn<>("First upload");
        createTimeColumn.setCellValueFactory(o -> o.getValue().createTimeProperty());
        createTimeColumn.setMinWidth(160);
        tableView.getColumns().add(createTimeColumn);

        TableColumn<MapFX, OffsetDateTime> updateTimeColumn = new TableColumn<>("Last update");
        updateTimeColumn.setCellValueFactory(o -> o.getValue().updateTimeProperty());
        updateTimeColumn.setMinWidth(160);
        tableView.getColumns().add(updateTimeColumn);

        applyCopyContextMenus(tableView, extractors);
    }


    public static void buildModTableView(TableView<ModFX> tableView, ObservableList<ModFX> data) {
        tableView.setItems(data);
        HashMap<TableColumn<ModFX, ?>, Function<ModFX, ?>> extractors = new HashMap<>();

        TableColumn<ModFX, String> idColumn = new TableColumn<>("Mod ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setMinWidth(100);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, ModFX::getId);

        TableColumn<ModFX, String> nameColumn = new TableColumn<>("Name");
        nameColumn.setCellValueFactory(o -> o.getValue().displayNameProperty());
        nameColumn.setMinWidth(200);
        tableView.getColumns().add(nameColumn);
        extractors.put(nameColumn, ModFX::getDisplayName);

        TableColumn<ModFX, PlayerFX> uploaderColumn = new TableColumn<>("Uploader");
        uploaderColumn.setCellValueFactory(o -> o.getValue().uploaderProperty());
        uploaderColumn.setCellFactory(o -> getPlayerFXTableCell());
        uploaderColumn.setMinWidth(200);
        tableView.getColumns().add(uploaderColumn);
        extractors.put(uploaderColumn, modFX -> modFX.getUploader().getLogin());

        TableColumn<ModFX, String> authorColumn = new TableColumn<>("Author");
        authorColumn.setCellValueFactory(o -> o.getValue().authorProperty());
        authorColumn.setMinWidth(200);
        tableView.getColumns().add(authorColumn);
        extractors.put(authorColumn, modFX -> modFX.getUploader().getLogin());

        TableColumn<ModFX, Boolean> recommendColumn = new TableColumn<>("Recommended");
        recommendColumn.setCellValueFactory(o -> o.getValue().recommendedProperty());
        recommendColumn.setCellFactory(CheckBoxTableCell.forTableColumn(recommendColumn));
        recommendColumn.setMinWidth(100);
        tableView.getColumns().add(recommendColumn);

        TableColumn<ModFX, OffsetDateTime> createTimeColumn = new TableColumn<>("First upload");
        createTimeColumn.setCellValueFactory(o -> o.getValue().createTimeProperty());
        createTimeColumn.setMinWidth(160);
        tableView.getColumns().add(createTimeColumn);

        TableColumn<ModFX, OffsetDateTime> updateTimeColumn = new TableColumn<>("Last update");
        updateTimeColumn.setCellValueFactory(o -> o.getValue().updateTimeProperty());
        updateTimeColumn.setMinWidth(160);
        tableView.getColumns().add(updateTimeColumn);

        applyCopyContextMenus(tableView, extractors);
    }


    @NotNull
    private static <T> TableCell<T, PlayerFX> getPlayerFXTableCell() {
        return new TableCell<T, PlayerFX>() {
            Label label;

            {
                label = new Label();
                setGraphic(label);
            }

            @Override
            protected void updateItem(PlayerFX item, boolean empty) {
                super.updateItem(item, empty);

                if (empty) {
                    label.setText("");
                } else if (item == null) {
                    label.setText("unknown");
                } else {
                    label.setText(MessageFormat.format("{0} [id = {1}]", item.getLogin(), item.getId()));
                }
            }
        };
    }

    public static void buildMapTreeView(TreeTableView<MapTableItemAdapter> mapTreeView) {
        TreeTableColumn<MapTableItemAdapter, String> idColumn = new TreeTableColumn<>("ID");
        idColumn.setCellValueFactory(new TreeItemPropertyValueFactory<>("id"));
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setMinWidth(100);
        mapTreeView.getColumns().add(idColumn);

        TreeTableColumn<MapTableItemAdapter, String> nameColumn = new TreeTableColumn<>("Name / Description");
        nameColumn.setCellValueFactory(new TreeItemPropertyValueFactory<>("nameOrDescription"));
        nameColumn.setMinWidth(300);
        mapTreeView.getColumns().add(nameColumn);

        TreeTableColumn<MapTableItemAdapter, ComparableVersion> versionColumn = new TreeTableColumn<>("Version");
        versionColumn.setCellValueFactory(new TreeItemPropertyValueFactory<>("version"));
        mapTreeView.getColumns().add(versionColumn);

        TreeTableColumn<MapTableItemAdapter, String> sizeColumn = new TreeTableColumn<>("Size");
        sizeColumn.setCellValueFactory(new TreeItemPropertyValueFactory<>("size"));
        sizeColumn.setMinWidth(130);
        mapTreeView.getColumns().add(sizeColumn);

        TreeTableColumn<MapTableItemAdapter, String> filenameColumn = new TreeTableColumn<>("Filename");
        filenameColumn.setCellValueFactory(new TreeItemPropertyValueFactory<>("filename"));
        filenameColumn.setMinWidth(300);
        mapTreeView.getColumns().add(filenameColumn);

        TreeTableColumn<MapTableItemAdapter, String> isRankedColumn = new TreeTableColumn<>("Ranked");
        isRankedColumn.setCellValueFactory(new TreeItemPropertyValueFactory<>("ranked"));
        mapTreeView.getColumns().add(isRankedColumn);

        TreeTableColumn<MapTableItemAdapter, String> isHiddenColumn = new TreeTableColumn<>("Hidden");
        isHiddenColumn.setCellValueFactory(new TreeItemPropertyValueFactory<>("hidden"));
        mapTreeView.getColumns().add(isHiddenColumn);

        TreeItem<MapTableItemAdapter> rootTreeItem = new TreeItem<>(new MapTableItemAdapter(new Map()));
        mapTreeView.setRoot(rootTreeItem);
        mapTreeView.setShowRoot(false);
    }

    public static void buildMapFeedTableView(@NotNull TableView<MapVersionFX> tableView, @NotNull ObservableList<MapVersionFX> data, @Nullable Consumer<MapVersionFX> onToggleHide) {
        tableView.setItems(data);
        HashMap<TableColumn<MapVersionFX, ?>, Function<MapVersionFX, ?>> extractors = new HashMap<>();

        TableColumn<MapVersionFX, String> idColumn = new TableColumn<>("Map Version ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setMinWidth(100);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, MapVersionFX::getId);

        TableColumn<MapVersionFX, String> mapIdColumn = new TableColumn<>("Map ID");
        mapIdColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(
                Optional.ofNullable(param.getValue())
                        .map(mapVersionFX -> mapVersionFX.getMap().getId())
                        .orElse(""))
        );
        mapIdColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        mapIdColumn.setMinWidth(50);
        tableView.getColumns().add(mapIdColumn);
        extractors.put(mapIdColumn, mapVersionFX -> mapVersionFX.getMap().getId());

        TableColumn<MapVersionFX, String> mapNameColumn = new TableColumn<>("Map Name");
        mapNameColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(
                Optional.ofNullable(param.getValue())
                        .map(mapVersionFX -> mapVersionFX.getMap().getDisplayName())
                        .orElse(""))
        );
        mapNameColumn.setMinWidth(150);
        tableView.getColumns().add(mapNameColumn);
        extractors.put(mapNameColumn, mapVersionFX -> mapVersionFX.getMap().getDisplayName());

        TableColumn<MapVersionFX, String> uploaderColumn = new TableColumn<>("Uploader");
        uploaderColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(
                Optional.ofNullable(param.getValue())
                        .map(mapVersionFX -> mapVersionFX.getMap().getAuthor().getRepresentation())
                        .orElse("")));
        uploaderColumn.setMinWidth(150);
        tableView.getColumns().add(uploaderColumn);
        extractors.put(uploaderColumn, mapVersionFX -> mapVersionFX.getMap().getAuthor().getRepresentation());

        TableColumn<MapVersionFX, ComparableVersion> versionColumn = new TableColumn<>("Version");
        versionColumn.setCellValueFactory(o -> o.getValue().versionProperty());
        versionColumn.setMinWidth(50);
        tableView.getColumns().add(versionColumn);
        extractors.put(versionColumn, MapVersionFX::getVersion);

        TableColumn<MapVersionFX, Boolean> rankedCheckBoxColumn = new TableColumn<>("Ranked");
        rankedCheckBoxColumn.setCellValueFactory(param -> param.getValue().rankedProperty());
        rankedCheckBoxColumn.setCellFactory(CheckBoxTableCell.forTableColumn(rankedCheckBoxColumn));
        tableView.getColumns().add(rankedCheckBoxColumn);

        TableColumn<MapVersionFX, Boolean> hiddenColumn = new TableColumn<>("Hidden");
        hiddenColumn.setCellValueFactory(o -> o.getValue().hiddenProperty());
        hiddenColumn.setCellFactory(CheckBoxTableCell.forTableColumn(hiddenColumn));
        tableView.getColumns().add(hiddenColumn);

        TableColumn<MapVersionFX, Number> widthColumn = new TableColumn<>("Width");
        widthColumn.setCellValueFactory(o -> o.getValue().widthProperty());
        widthColumn.setMinWidth(50);
        tableView.getColumns().add(widthColumn);
        extractors.put(widthColumn, MapVersionFX::getWidth);

        TableColumn<MapVersionFX, Number> heightColumn = new TableColumn<>("Height");
        heightColumn.setCellValueFactory(o -> o.getValue().heightProperty());
        heightColumn.setMinWidth(50);
        tableView.getColumns().add(heightColumn);
        extractors.put(heightColumn, MapVersionFX::getHeight);

        TableColumn<MapVersionFX, Number> maxPlayersColumn = new TableColumn<>("Max players");
        maxPlayersColumn.setCellValueFactory(o -> o.getValue().maxPlayersProperty());
        maxPlayersColumn.setMinWidth(50);
        tableView.getColumns().add(maxPlayersColumn);
        extractors.put(maxPlayersColumn, MapVersionFX::getMaxPlayers);

        TableColumn<MapVersionFX, String> versionDescriptionColumn = new TableColumn<>("Version description");
        versionDescriptionColumn.setCellValueFactory(o -> o.getValue().descriptionProperty());
        versionDescriptionColumn.setMinWidth(250);
        tableView.getColumns().add(versionDescriptionColumn);
        extractors.put(versionDescriptionColumn, MapVersionFX::getDescription);

        TableColumn<MapVersionFX, URL> downloadUrlColumn = new TableColumn<>("Download URL");
        downloadUrlColumn.setCellValueFactory(o -> o.getValue().downloadUrlProperty());
        downloadUrlColumn.setMinWidth(400);
        tableView.getColumns().add(downloadUrlColumn);
        extractors.put(downloadUrlColumn, MapVersionFX::getDownloadUrl);

        if (onToggleHide != null) {
            TableColumn<MapVersionFX, MapVersionFX> toggleHideColumn = new TableColumn<>("Action");
            toggleHideColumn.setMinWidth(50);
            toggleHideColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(param.getValue()));
            toggleHideColumn.setCellFactory(param -> new TableCell<MapVersionFX, MapVersionFX>() {
                @Override
                protected void updateItem(MapVersionFX mapVersionFX, boolean empty) {
                    super.updateItem(mapVersionFX, empty);
                    if (!empty) {
                        Button button = new Button();
                        button.textProperty().bind(Bindings.createStringBinding(() -> mapVersionFX.hiddenProperty().get() ? "Unhide" : "Hide", mapVersionFX.hiddenProperty()));
                        button.setOnMouseClicked(event -> onToggleHide.accept(mapVersionFX));
                        setGraphic(button);
                        return;
                    }
                    setGraphic(null);
                }
            });
            tableView.getColumns().add(toggleHideColumn);
        }

        applyCopyContextMenus(tableView, extractors);
    }

    public static void buildPlayersGamesTable(TableView<GamePlayerStatsFX> tableView, String replayDownloadFormat, PlatformService platformService) {
        HashMap<TableColumn<GamePlayerStatsFX, ?>, Function<GamePlayerStatsFX, ?>> extractors = new HashMap<>();

        TableColumn<GamePlayerStatsFX, String> gameIdColumn = new TableColumn<>("Game ID");
        gameIdColumn.setCellValueFactory(o -> o.getValue().getGame().idProperty());
        gameIdColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        gameIdColumn.setMinWidth(100);
        tableView.getColumns().add(gameIdColumn);
        extractors.put(gameIdColumn, gamePlayerStatsFX -> gamePlayerStatsFX.getGame().getId());

        TableColumn<GamePlayerStatsFX, String> gameNameColumn = new TableColumn<>("Game Name");
        gameNameColumn.setCellValueFactory(o -> o.getValue().getGame().nameProperty());
        gameNameColumn.setMinWidth(100);
        tableView.getColumns().add(gameNameColumn);
        extractors.put(gameNameColumn, gamePlayerStatsFX -> gamePlayerStatsFX.getGame().getName());

        TableColumn<GamePlayerStatsFX, String> rankedColumn = new TableColumn<>("Game Validity");
        rankedColumn.setCellValueFactory(o -> new SimpleObjectProperty<>(
                o.getValue().getGame().getValidity().name()
        ));
        rankedColumn.setComparator(Comparator.naturalOrder());
        rankedColumn.setMinWidth(120);
        tableView.getColumns().add(rankedColumn);
        extractors.put(rankedColumn, gamePlayerStatsFX -> gamePlayerStatsFX.getGame().getValidity());

        TableColumn<GamePlayerStatsFX, Integer> beforeGameRatingColumn = new TableColumn<>("Rating Before Game");
        beforeGameRatingColumn.setCellValueFactory(o -> o.getValue().beforeRatingProperty());
        beforeGameRatingColumn.setMinWidth(150);
        tableView.getColumns().add(beforeGameRatingColumn);
        extractors.put(beforeGameRatingColumn, GamePlayerStatsFX::getBeforeRating);

        TableColumn<GamePlayerStatsFX, Number> afterGameRatingColumn = new TableColumn<>("Rating Change");
        afterGameRatingColumn.setCellValueFactory(o -> o.getValue().ratingChangeProperty());
        afterGameRatingColumn.setMinWidth(100);

// Set a cell factory to customize the appearance of cells
        afterGameRatingColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Number ratingChange, boolean empty) {
                super.updateItem(ratingChange, empty);

                if (empty || ratingChange == null) {
                    setText(null);
                    setStyle(""); // Reset cell style if the cell is empty
                } else {
                    setText(ratingChange.toString());

                    // Customize cell style based on the value of ratingChange
                    if (ratingChange.doubleValue() > 0) {
                        setStyle("-fx-text-fill: #C7E1C7;"); // Lighter green color
                    } else if (ratingChange.doubleValue() < 0) {
                        setStyle("-fx-text-fill: red;");
                    } else {
                        setStyle(""); // Reset cell style for zero rating change
                    }
                }
            }
        });

        tableView.getColumns().add(afterGameRatingColumn);
        extractors.put(afterGameRatingColumn, GamePlayerStatsFX::getRatingChange);


        TableColumn<GamePlayerStatsFX, OffsetDateTime> scoreTimeDateColumn = new TableColumn<>("Score Time");
        DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
                .withLocale(Locale.getDefault())
                .withZone(TimeZone.getDefault().toZoneId());
        scoreTimeDateColumn.setCellValueFactory(o ->
                o.getValue().scoreTimeProperty()
        );
        scoreTimeDateColumn.setCellFactory(param -> new TableCell<GamePlayerStatsFX, OffsetDateTime>() {
            Label label;

            {
                label = new Label();
                setGraphic(label);
            }

            @Override
            protected void updateItem(OffsetDateTime item, boolean empty) {
                super.updateItem(item, empty);
                label.setVisible(!empty);
                label.setText(item == null ? "unknown date" : item.format(dateTimeFormatter));
            }
        });
        scoreTimeDateColumn.setComparator(Comparator.naturalOrder());
        scoreTimeDateColumn.setMinWidth(150);
        tableView.getColumns().add(scoreTimeDateColumn);

        TableColumn<GamePlayerStatsFX, String> replayUrlColumn = new TableColumn<>("Replay");
        replayUrlColumn.setCellValueFactory(o ->
                Bindings.createStringBinding(() -> o.getValue().getGame().getReplayUrl(replayDownloadFormat))
        );
        replayUrlColumn.setCellFactory(param -> new TableCell<GamePlayerStatsFX, String>() {
            Button button;

            {
                button = new Button("Download Replay");
                setGraphic(button);
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                button.setVisible(!empty && item != null);
                button.setOnAction(event -> platformService.showDocument(item));
            }
        });
        replayUrlColumn.setSortable(false);
        replayUrlColumn.setMinWidth(150);
        tableView.getColumns().add(replayUrlColumn);

        applyCopyContextMenus(tableView, extractors);
    }

    public static void buildMapVersionTableView(TableView<MapVersionFX> tableView, ObservableList<MapVersionFX> data) {
        tableView.setItems(data);
        HashMap<TableColumn<MapVersionFX, ?>, Function<MapVersionFX, ?>> extractors = new HashMap<>();

        TableColumn<MapVersionFX, String> idColumn = new TableColumn<>("Version ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setMinWidth(100);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, MapVersionFX::getId);

        TableColumn<MapVersionFX, ComparableVersion> nameColumn = new TableColumn<>("Version No.");
        nameColumn.setCellValueFactory(o -> o.getValue().versionProperty());
        nameColumn.setMinWidth(100);
        tableView.getColumns().add(nameColumn);
        extractors.put(nameColumn, MapVersionFX::getVersion);

        TableColumn<MapVersionFX, Boolean> rankedCheckBoxColumn = new TableColumn<>("Ranked");
        rankedCheckBoxColumn.setCellValueFactory(param -> param.getValue().rankedProperty());
        rankedCheckBoxColumn.setCellFactory(CheckBoxTableCell.forTableColumn(rankedCheckBoxColumn));
        tableView.getColumns().add(rankedCheckBoxColumn);

        TableColumn<MapVersionFX, Boolean> hiddenColumn = new TableColumn<>("Hidden");
        hiddenColumn.setCellValueFactory(o -> o.getValue().hiddenProperty());
        hiddenColumn.setCellFactory(CheckBoxTableCell.forTableColumn(hiddenColumn));
        tableView.getColumns().add(hiddenColumn);

        TableColumn<MapVersionFX, Number> maxPlayersColumn = new TableColumn<>("Max Players");
        maxPlayersColumn.setCellValueFactory(o -> o.getValue().maxPlayersProperty());
        maxPlayersColumn.setMinWidth(130);
        tableView.getColumns().add(maxPlayersColumn);

        TableColumn<MapVersionFX, Number> widthColumn = new TableColumn<>("Width");
        widthColumn.setCellValueFactory(o -> o.getValue().widthProperty());
        tableView.getColumns().add(widthColumn);

        TableColumn<MapVersionFX, Number> heightColumn = new TableColumn<>("Height");
        heightColumn.setCellValueFactory(o -> o.getValue().heightProperty());
        tableView.getColumns().add(heightColumn);

        TableColumn<MapVersionFX, String> descriptionColumn = new TableColumn<>("Description");
        descriptionColumn.setCellValueFactory(o -> o.getValue().descriptionProperty());
        descriptionColumn.setMinWidth(300);
        tableView.getColumns().add(descriptionColumn);
        extractors.put(descriptionColumn, MapVersionFX::getDescription);


        TableColumn<MapVersionFX, OffsetDateTime> createTimeColumn = new TableColumn<>("Uploaded");
        createTimeColumn.setCellValueFactory(o -> o.getValue().createTimeProperty());
        createTimeColumn.setMinWidth(160);
        tableView.getColumns().add(createTimeColumn);

        TableColumn<MapVersionFX, OffsetDateTime> updateTimeColumn = new TableColumn<>("Last update");
        updateTimeColumn.setCellValueFactory(o -> o.getValue().updateTimeProperty());
        updateTimeColumn.setMinWidth(160);
        tableView.getColumns().add(updateTimeColumn);

        ContextMenu contextMenu = applyCopyContextMenus(tableView, extractors);
        contextMenu.getItems().add(buildCopyContextMenuItem("Download URL", () -> {
            MapVersionFX mapVersionFX = tableView.getSelectionModel().getSelectedItem();
            return mapVersionFX == null ? null : mapVersionFX.getDownloadUrl().toString();
        }));
    }


    public static void buildModVersionTableView(TableView<ModVersionFX> tableView, ObservableList<ModVersionFX> data) {
        tableView.setItems(data);
        HashMap<TableColumn<ModVersionFX, ?>, Function<ModVersionFX, ?>> extractors = new HashMap<>();

        TableColumn<ModVersionFX, String> idColumn = new TableColumn<>("Version ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setMinWidth(100);
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, ModVersionFX::getId);

        TableColumn<ModVersionFX, String> nameColumn = new TableColumn<>("Version No.");
        nameColumn.setCellValueFactory(o -> Bindings.createStringBinding(() -> o.getValue().getVersion().toString()));
        nameColumn.setMinWidth(100);
        tableView.getColumns().add(nameColumn);
        extractors.put(nameColumn, ModVersionFX::getVersion);

        TableColumn<ModVersionFX, String> uidColumn = new TableColumn<>("UID");
        uidColumn.setCellValueFactory(o -> o.getValue().uidProperty());
        uidColumn.setMinWidth(280);
        tableView.getColumns().add(uidColumn);
        extractors.put(uidColumn, ModVersionFX::getUid);

        TableColumn<ModVersionFX, Boolean> rankedCheckBoxColumn = new TableColumn<>("Ranked");
        rankedCheckBoxColumn.setCellValueFactory(param -> param.getValue().rankedProperty());
        rankedCheckBoxColumn.setCellFactory(CheckBoxTableCell.forTableColumn(rankedCheckBoxColumn));
        tableView.getColumns().add(rankedCheckBoxColumn);

        TableColumn<ModVersionFX, Boolean> hiddenColumn = new TableColumn<>("Hidden");
        hiddenColumn.setCellValueFactory(o -> o.getValue().hiddenProperty());
        hiddenColumn.setCellFactory(CheckBoxTableCell.forTableColumn(hiddenColumn));
        tableView.getColumns().add(hiddenColumn);

        TableColumn<ModVersionFX, String> descriptionColumn = new TableColumn<>("Description");
        descriptionColumn.setCellValueFactory(o -> o.getValue().descriptionProperty());
        descriptionColumn.setMinWidth(300);
        tableView.getColumns().add(descriptionColumn);
        extractors.put(descriptionColumn, ModVersionFX::getDescription);


        TableColumn<ModVersionFX, OffsetDateTime> createTimeColumn = new TableColumn<>("Uploaded");
        createTimeColumn.setCellValueFactory(o -> o.getValue().createTimeProperty());
        createTimeColumn.setMinWidth(160);
        tableView.getColumns().add(createTimeColumn);

        TableColumn<ModVersionFX, OffsetDateTime> updateTimeColumn = new TableColumn<>("Last update");
        updateTimeColumn.setCellValueFactory(o -> o.getValue().updateTimeProperty());
        updateTimeColumn.setMinWidth(160);
        tableView.getColumns().add(updateTimeColumn);

        ContextMenu contextMenu = applyCopyContextMenus(tableView, extractors);
        contextMenu.getItems().add(buildCopyContextMenuItem("Download URL", () -> {
            ModVersionFX modVersionFX = tableView.getSelectionModel().getSelectedItem();
            return modVersionFX == null ? null : modVersionFX.getDownloadUrl().toString();
        }));
    }


    public static void buildNotesTableView(TableView<UserNoteFX> tableView, ObservableList<UserNoteFX> data, boolean includeUserId) {
        tableView.setItems(data);
        HashMap<TableColumn<UserNoteFX, ?>, Function<UserNoteFX, ?>> extractors = new HashMap<>();

        TableColumn<UserNoteFX, String> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, UserNoteFX::getId);

        if (includeUserId) {
            TableColumn<UserNoteFX, String> userColumn = new TableColumn<>("Player");
            userColumn.setCellValueFactory(o -> {
                PlayerFX user = o.getValue().getPlayer();

                SimpleStringProperty simpleStringProperty = new SimpleStringProperty();
                simpleStringProperty.bind(Bindings.createStringBinding(() -> user.getLogin() + " [id " + user.getId() + "]",
                        user.loginProperty(), user.idProperty()));
                return simpleStringProperty;
            });
            tableView.getColumns().add(userColumn);
            extractors.put(userColumn, userNoteFX -> userNoteFX.getPlayer().getLogin());
        }

        TableColumn<UserNoteFX, Boolean> watchedCheckBoxColumn = new TableColumn<>("Watched");
        watchedCheckBoxColumn.setCellValueFactory(param -> param.getValue().watchedProperty());
        watchedCheckBoxColumn.setCellFactory(CheckBoxTableCell.forTableColumn(watchedCheckBoxColumn));
        watchedCheckBoxColumn.setEditable(true);
        tableView.getColumns().add(watchedCheckBoxColumn);

        TableColumn<UserNoteFX, String> noteColumn = new TableColumn<>("Note");
        noteColumn.setCellValueFactory(param -> param.getValue().noteProperty());
        noteColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        noteColumn.setEditable(true);
        noteColumn.setMinWidth(600);
        tableView.getColumns().add(noteColumn);
        extractors.put(noteColumn, UserNoteFX::getNote);

        TableColumn<UserNoteFX, String> authorColumn = new TableColumn<>("Author");
        authorColumn.setCellValueFactory(o -> {
            PlayerFX author = o.getValue().getAuthor();

            SimpleStringProperty simpleStringProperty = new SimpleStringProperty();
            simpleStringProperty.bind(Bindings.createStringBinding(() -> author.getLogin() + " [id " + author.getId() + "]",
                    author.loginProperty(), author.idProperty()));
            return simpleStringProperty;
        });
        authorColumn.setMinWidth(150);
        tableView.getColumns().add(authorColumn);
        extractors.put(authorColumn, userNoteFX -> userNoteFX.getAuthor().getLogin());

        TableColumn<UserNoteFX, OffsetDateTime> createTimeColumn = new TableColumn<>("Created");
        createTimeColumn.setCellValueFactory(o -> o.getValue().createTimeProperty());
        createTimeColumn.setMinWidth(160);
        tableView.getColumns().add(createTimeColumn);

        TableColumn<UserNoteFX, OffsetDateTime> updateTimeColumn = new TableColumn<>("Last update");
        updateTimeColumn.setCellValueFactory(o -> o.getValue().updateTimeProperty());
        updateTimeColumn.setMinWidth(160);
        tableView.getColumns().add(updateTimeColumn);

        applyCopyContextMenus(tableView, extractors);
    }

    public static void fillMapTreeView(TreeTableView<MapTableItemAdapter> mapTreeView, Stream<Map> mapStream) {
        mapStream.forEach(map -> {
            TreeItem<MapTableItemAdapter> mapItem = new TreeItem<>(new MapTableItemAdapter(map));
            mapTreeView.getRoot().getChildren().add(mapItem);

            map.getVersions().forEach(mapVersion -> mapItem.getChildren().add(new TreeItem<>(new MapTableItemAdapter(mapVersion))));
        });
    }

    public static void buildCategoryTable(TableView<TutorialCategoryFX> categoryTableView, TutorialService tutorialService, Runnable refresh) {
        categoryTableView.setEditable(true);
        HashMap<TableColumn<TutorialCategoryFX, ?>, Function<TutorialCategoryFX, ?>> extractors = new HashMap<>();

        TableColumn<TutorialCategoryFX, Number> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        categoryTableView.getColumns().add(idColumn);
        extractors.put(idColumn, TutorialCategoryFX::getId);

        TableColumn<TutorialCategoryFX, String> categoryKeyColumn = new TableColumn<>("Category key  ✏");
        categoryKeyColumn.getStyleClass().add("editable");
        categoryKeyColumn.setCellValueFactory(param -> param.getValue().categoryKeyProperty());
        categoryKeyColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        categoryKeyColumn.setEditable(true);
        categoryKeyColumn.setMinWidth(300);
        categoryTableView.getColumns().add(categoryKeyColumn);
        categoryKeyColumn.setOnEditCommit(event -> {
            TutorialCategoryFX rowValue = event.getRowValue();
            rowValue.setCategoryKey(event.getNewValue());
            tutorialService.updateCategory(rowValue);
            refresh.run();
        });
        extractors.put(categoryKeyColumn, TutorialCategoryFX::getCategoryKey);

        TableColumn<TutorialCategoryFX, String> categoryColumn = new TableColumn<>("Category");
        categoryColumn.setCellValueFactory(param -> param.getValue().categoryProperty());
        categoryColumn.setEditable(false);
        categoryColumn.setMinWidth(300);
        categoryTableView.getColumns().add(categoryColumn);
        extractors.put(categoryColumn, TutorialCategoryFX::getCategory);

        applyCopyContextMenus(categoryTableView, extractors);
    }

    public static void buildTutorialTable(TableView<TutorialFx> tutorialTableView, TutorialService tutorialService, Logger log, Runnable refresh) {
        tutorialTableView.setEditable(true);
        HashMap<TableColumn<TutorialFx, ?>, Function<TutorialFx, ?>> extractors = new HashMap<>();

        TableColumn<TutorialFx, Number> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        tutorialTableView.getColumns().add(idColumn);
        extractors.put(idColumn, TutorialFx::getId);

        TableColumn<TutorialFx, String> titleKeyColumn = new TableColumn<>("Title Key ✏");
        titleKeyColumn.getStyleClass().add("editable");
        titleKeyColumn.setCellValueFactory(param -> param.getValue().titleKeyProperty());
        titleKeyColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        titleKeyColumn.setEditable(true);
        titleKeyColumn.setMinWidth(150);
        tutorialTableView.getColumns().add(titleKeyColumn);
        titleKeyColumn.setOnEditCommit(event -> {
            TutorialFx rowValue = event.getRowValue();
            rowValue.setTitleKey(event.getNewValue());
            tutorialService.updateTutorial(rowValue);
            refresh.run();
        });
        extractors.put(titleKeyColumn, TutorialFx::getTitleKey);

        TableColumn<TutorialFx, String> titleColumn = new TableColumn<>("Title");
        titleColumn.setCellValueFactory(param -> param.getValue().titleProperty());
        titleColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        titleColumn.setEditable(false);
        titleColumn.setMinWidth(150);
        tutorialTableView.getColumns().add(titleColumn);
        extractors.put(titleColumn, TutorialFx::getTitle);

        TableColumn<TutorialFx, String> descriptionKeyColumn = new TableColumn<>("Description Key ✏");
        descriptionKeyColumn.getStyleClass().add("editable");
        descriptionKeyColumn.setCellValueFactory(param -> param.getValue().descriptionKeyProperty());
        descriptionKeyColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        descriptionKeyColumn.setEditable(true);
        descriptionKeyColumn.setMinWidth(200);
        tutorialTableView.getColumns().add(descriptionKeyColumn);
        descriptionKeyColumn.setOnEditCommit(event -> {
            TutorialFx rowValue = event.getRowValue();
            rowValue.setDescriptionKey(event.getNewValue());
            tutorialService.updateTutorial(rowValue);
            refresh.run();
        });
        extractors.put(descriptionKeyColumn, TutorialFx::getDescriptionKey);

        TableColumn<TutorialFx, String> descriptionColumn = new TableColumn<>("Description HTML");
        descriptionColumn.setCellValueFactory(param -> param.getValue().descriptionProperty());
        descriptionColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        descriptionColumn.setEditable(false);
        descriptionColumn.setMinWidth(150);
        tutorialTableView.getColumns().add(descriptionColumn);
        extractors.put(descriptionColumn, TutorialFx::getDescription);

        TableColumn<TutorialFx, String> imageColumn = new TableColumn<>("Image File Name ✏");
        imageColumn.getStyleClass().add("editable");
        imageColumn.setCellValueFactory(param -> param.getValue().imageProperty());
        imageColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        imageColumn.setEditable(true);
        imageColumn.setMinWidth(200);
        tutorialTableView.getColumns().add(imageColumn);
        imageColumn.setOnEditCommit(event -> {
            TutorialFx rowValue = event.getRowValue();
            rowValue.setImage(event.getNewValue());
            tutorialService.updateTutorial(rowValue);
        });
        extractors.put(imageColumn, TutorialFx::getImage);

        TableColumn<TutorialFx, Number> categoryColumn = new TableColumn<>("Category ID ✏");
        categoryColumn.getStyleClass().add("editable");
        categoryColumn.setCellValueFactory(param -> param.getValue().getCategory().idProperty());
        categoryColumn.setCellFactory(TextAreaTableCell.forTableColumn(new StringConverter<Number>() {
            @Override
            public String toString(Number object) {
                return String.valueOf(object);
            }

            @Override
            public Number fromString(String string) {
                try {
                    int i = Integer.parseInt(string);
                    return i;
                } catch (Exception e) {
                    log.error("Error parsing integer for category", e);
                }
                return 0;
            }
        }));
        categoryColumn.setEditable(true);
        categoryColumn.setMinWidth(100);
        tutorialTableView.getColumns().add(categoryColumn);
        categoryColumn.setOnEditCommit(event -> {
            Number newValue = event.getNewValue();
            try {
                TutorialFx rowValue = event.getRowValue();
                TutorialCategoryFX tutorialCategoryFX = new TutorialCategoryFX();
                tutorialCategoryFX.setId(newValue.intValue());
                rowValue.setCategory(tutorialCategoryFX);
                tutorialService.updateTutorial(rowValue);
            } catch (Exception e) {
                log.error("Failed to update category key", e);
                ViewHelper.errorDialog("Category ID update failed", String.format("Update of category id to '%d' failed, did you check that this is a valid value?", newValue.intValue()));
                throw e;
            }
        });
        extractors.put(categoryColumn, tutorialFx -> tutorialFx.getCategory().toString());

        TableColumn<TutorialFx, Number> ordinalColumn = new TableColumn<>("Ordinal ✏");
        ordinalColumn.getStyleClass().add("editable");
        ordinalColumn.setCellValueFactory(param -> param.getValue().ordinalProperty());
        ordinalColumn.setCellFactory(TextAreaTableCell.forTableColumn(new StringConverter<Number>() {
            @Override
            public String toString(Number object) {
                return String.valueOf(object);
            }

            @Override
            public Number fromString(String string) {
                try {
                    int i = Integer.parseInt(string);
                    return i;
                } catch (Exception e) {
                    log.error("Error parsing integer for tutorial ordinal", e);
                }
                return 0;
            }
        }));
        ordinalColumn.setEditable(true);
        ordinalColumn.setMinWidth(20);
        tutorialTableView.getColumns().add(ordinalColumn);
        ordinalColumn.setOnEditCommit(event -> {
            TutorialFx rowValue = event.getRowValue();
            rowValue.setOrdinal(event.getNewValue().intValue());
            tutorialService.updateTutorial(rowValue);
        });
        extractors.put(ordinalColumn, TutorialFx::getOrdinal);

        TableColumn<TutorialFx, Boolean> launchColumn = new TableColumn<>("Launchable ✏");
        launchColumn.getStyleClass().add("editable");
        launchColumn.setCellValueFactory(param -> param.getValue().launchableProperty());
        Callback<TableColumn<TutorialFx, Boolean>, TableCell<TutorialFx, Boolean>> value = CheckBoxTableCell.forTableColumn(launchColumn);
        launchColumn.setCellFactory(value);
        launchColumn.setEditable(true);
        launchColumn.setMinWidth(10);
        tutorialTableView.getColumns().add(launchColumn);

        TableColumn<TutorialFx, String> mapColumn = new TableColumn<>("MapVersion id ✏");
        mapColumn.getStyleClass().add("editable");
        mapColumn.setCellValueFactory(param -> {
            MapVersionFX mapVersion = param.getValue().getMapVersion();
            return mapVersion == null ? new SimpleStringProperty("") : mapVersion.idProperty();
        });
        mapColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        mapColumn.setEditable(true);
        mapColumn.setMinWidth(100);
        tutorialTableView.getColumns().add(mapColumn);
        mapColumn.setOnEditCommit(event -> {
            TutorialFx rowValue = event.getRowValue();
            String newValue = event.getNewValue();
            try {
                if (!newValue.isEmpty()) {
                    MapVersionFX mapVersionFX = new MapVersionFX();
                    mapVersionFX.setId(newValue);
                    rowValue.setMapVersion(mapVersionFX);
                    tutorialService.updateTutorial(rowValue);
                }
            } catch (Exception e) {
                log.error("Failed to update MapVersion ID", e);
                ViewHelper.errorDialog("MapVersion ID update failed", String.format("Update of MapVersion ID to '%s' failed, did you check that this is a valid value?", newValue));
                throw e;
            }
        });
        extractors.put(mapColumn, tutorialFx -> tutorialFx.getMapVersion().toString());

        TableColumn<TutorialFx, String> technicalNameColumn = new TableColumn<>("Technical Name ✏");
        technicalNameColumn.getStyleClass().add("editable");
        technicalNameColumn.setCellValueFactory(param -> param.getValue().technicalNameProperty());
        technicalNameColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        technicalNameColumn.setEditable(true);
        technicalNameColumn.setMinWidth(200);
        tutorialTableView.getColumns().add(technicalNameColumn);
        technicalNameColumn.setOnEditCommit(event -> {
            TutorialFx rowValue = event.getRowValue();
            rowValue.setTechnicalName(event.getNewValue());
            tutorialService.updateTutorial(rowValue);
            refresh.run();
        });
        extractors.put(technicalNameColumn, TutorialFx::getTechnicalName);

        applyCopyContextMenus(tutorialTableView, extractors);
    }


    public static void buildMessagesTable(TableView<MessageFx> messageTableView, MessagesService messagesService, Logger log) {
        messageTableView.setEditable(true);
        HashMap<TableColumn<MessageFx, ?>, Function<MessageFx, ?>> extractors = new HashMap<>();

        TableColumn<MessageFx, String> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        messageTableView.getColumns().add(idColumn);
        extractors.put(idColumn, MessageFx::getId);

        TableColumn<MessageFx, String> messageKeyColumn = new TableColumn<>("Key ✏");
        messageKeyColumn.getStyleClass().add("editable");
        messageKeyColumn.setCellValueFactory(param -> param.getValue().keyProperty());
        messageKeyColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        messageKeyColumn.setEditable(true);
        messageKeyColumn.setMinWidth(150);
        messageTableView.getColumns().add(messageKeyColumn);
        messageKeyColumn.setOnEditCommit(event -> {
            MessageFx rowValue = event.getRowValue();
            rowValue.setKey(event.getNewValue());
            messagesService.updateMessage(rowValue);
        });
        extractors.put(messageKeyColumn, MessageFx::getKey);

        TableColumn<MessageFx, String> languageColumn = new TableColumn<>("Language ✏");
        languageColumn.getStyleClass().add("editable");
        languageColumn.setCellValueFactory(param -> param.getValue().languageProperty());
        languageColumn.setCellFactory(TextAreaTableCell.forTableColumn(new DefaultStringConverter(), 2));
        languageColumn.setEditable(true);
        languageColumn.setMinWidth(150);
        messageTableView.getColumns().add(languageColumn);
        languageColumn.setOnEditCommit(event -> {
            MessageFx rowValue = event.getRowValue();
            rowValue.setLanguage(event.getNewValue());
            messagesService.updateMessage(rowValue);
        });
        extractors.put(languageColumn, MessageFx::getLanguage);

        TableColumn<MessageFx, String> regionColumn = new TableColumn<>("Region ✏");
        regionColumn.getStyleClass().add("editable");
        regionColumn.setCellValueFactory(param -> param.getValue().regionProperty());
        regionColumn.setCellFactory(TextAreaTableCell.forTableColumn(new DefaultStringConverter(), 2));
        regionColumn.setEditable(true);
        regionColumn.setMinWidth(150);
        messageTableView.getColumns().add(regionColumn);
        regionColumn.setOnEditCommit(event -> {
            MessageFx rowValue = event.getRowValue();
            rowValue.setRegion(event.getNewValue());
            messagesService.updateMessage(rowValue);
        });
        extractors.put(regionColumn, MessageFx::getRegion);

        TableColumn<MessageFx, String> valueColumn = new TableColumn<>("Value ✏");
        valueColumn.setCellValueFactory(param -> param.getValue().valueProperty());
        valueColumn.getStyleClass().add("editable");
        valueColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        valueColumn.setEditable(true);
        valueColumn.setMinWidth(150);
        messageTableView.getColumns().add(valueColumn);
        valueColumn.setOnEditCommit(event -> {
            MessageFx rowValue = event.getRowValue();
            rowValue.setValue(event.getNewValue());
            messagesService.updateMessage(rowValue);
        });
        extractors.put(valueColumn, MessageFx::getValue);

        applyCopyContextMenus(messageTableView, extractors);
    }


    public static void buildSubjectTable(TableView<VotingSubjectFX> tableView, VotingService votingService, Logger log, Runnable refresh) {
        tableView.setEditable(true);
        HashMap<TableColumn<VotingSubjectFX, ?>, Function<VotingSubjectFX, ?>> extractors = new HashMap<>();
        makeTableCopyable(tableView, true);


        TableColumn<VotingSubjectFX, String> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, VotingSubjectFX::getId);

        TableColumn<VotingSubjectFX, String> subjectKeyColumn = new TableColumn<>("Subject key ✏");
        subjectKeyColumn.setCellValueFactory(param -> param.getValue().subjectKeyProperty());
        subjectKeyColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        subjectKeyColumn.setEditable(true);
        subjectKeyColumn.getStyleClass().add("editable");
        subjectKeyColumn.setMinWidth(100);
        tableView.getColumns().add(subjectKeyColumn);
        subjectKeyColumn.setOnEditCommit(event -> {
            VotingSubjectFX rowValue = event.getRowValue();
            VotingSubject votingSubject = new VotingSubject();
            votingSubject.setId(rowValue.getId());
            votingSubject.setSubjectKey(event.getNewValue());
            votingService.update(votingSubject);
            refresh.run();
        });
        extractors.put(subjectKeyColumn, VotingSubjectFX::getSubjectKey);

        TableColumn<VotingSubjectFX, String> subjectColumn = new TableColumn<>("Subject");
        subjectColumn.setCellValueFactory(param -> param.getValue().subjectProperty());
        subjectColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        subjectColumn.setEditable(false);
        subjectColumn.setMinWidth(150);
        tableView.getColumns().add(subjectColumn);
        extractors.put(subjectColumn, VotingSubjectFX::getSubject);

        TableColumn<VotingSubjectFX, String> descriptionKeyColumn = new TableColumn<>("Description Key ✏");
        descriptionKeyColumn.setCellValueFactory(param -> param.getValue().descriptionKeyProperty());
        descriptionKeyColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        descriptionKeyColumn.setEditable(true);
        descriptionKeyColumn.setMinWidth(150);
        descriptionKeyColumn.getStyleClass().add("editable");
        tableView.getColumns().add(descriptionKeyColumn);
        descriptionKeyColumn.setOnEditCommit(event -> {
            VotingSubjectFX rowValue = event.getRowValue();
            VotingSubject votingSubject = new VotingSubject();
            votingSubject.setId(rowValue.getId());
            votingSubject.setDescriptionKey(event.getNewValue());
            votingService.update(votingSubject);
            refresh.run();
        });
        extractors.put(descriptionKeyColumn, VotingSubjectFX::getDescriptionKey);

        TableColumn<VotingSubjectFX, String> descriptionColumn = new TableColumn<>("Description");
        descriptionColumn.setCellValueFactory(param -> param.getValue().descriptionProperty());
        descriptionColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        descriptionColumn.setEditable(false);
        descriptionColumn.setMinWidth(150);
        tableView.getColumns().add(descriptionColumn);
        extractors.put(descriptionKeyColumn, VotingSubjectFX::getDescription);

        TableColumn<VotingSubjectFX, Number> numberOfVotesColumn = new TableColumn<>("Number of votes");
        numberOfVotesColumn.setCellValueFactory(param -> param.getValue().numberOfVotesProperty());
        numberOfVotesColumn.setEditable(false);
        numberOfVotesColumn.setMinWidth(150);
        tableView.getColumns().add(numberOfVotesColumn);
        extractors.put(numberOfVotesColumn, VotingSubjectFX::getNumberOfVotes);

        TableColumn<VotingSubjectFX, String> topicUrlColumn = new TableColumn<>("Topic URL ✏");
        topicUrlColumn.setCellValueFactory(param -> param.getValue().topicUrlProperty());
        topicUrlColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        topicUrlColumn.setEditable(true);
        topicUrlColumn.getStyleClass().add("editable");
        topicUrlColumn.setMinWidth(150);
        tableView.getColumns().add(topicUrlColumn);
        topicUrlColumn.setOnEditCommit(event -> {
            VotingSubjectFX rowValue = event.getRowValue();
            VotingSubject votingSubject = new VotingSubject();
            votingSubject.setId(rowValue.getId());
            votingSubject.setTopicUrl(event.getNewValue());
            votingService.update(votingSubject);
            refresh.run();
        });
        extractors.put(topicUrlColumn, VotingSubjectFX::getTopicUrl);

        TableColumn<VotingSubjectFX, Boolean> revealColumn = new TableColumn<>("Results Revealed");
        revealColumn.setCellValueFactory(param -> param.getValue().revealWinnerProperty());
        Callback<TableColumn<VotingSubjectFX, Boolean>, TableCell<VotingSubjectFX, Boolean>> value = CheckBoxTableCell.forTableColumn(revealColumn);
        revealColumn.setCellFactory(value);
        revealColumn.setEditable(false);
        revealColumn.setMinWidth(10);
        tableView.getColumns().add(revealColumn);

        TableColumn<VotingSubjectFX, String> endDateColumn = new TableColumn<>("End Date");
        endDateColumn.setCellValueFactory(param -> param.getValue().endOfVoteTimeProperty().asString());
        endDateColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        endDateColumn.setEditable(false);
        endDateColumn.setMinWidth(150);
        tableView.getColumns().add(endDateColumn);
        extractors.put(endDateColumn, VotingSubjectFX::getEndOfVoteTime);

        TableColumn<VotingSubjectFX, String> beginDateColumn = new TableColumn<>("Begin Date");
        beginDateColumn.setCellValueFactory(param -> param.getValue().beginOfVoteTimeProperty().asString());
        beginDateColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        beginDateColumn.setEditable(false);
        beginDateColumn.setMinWidth(150);
        tableView.getColumns().add(beginDateColumn);
        extractors.put(beginDateColumn, VotingSubjectFX::getBeginOfVoteTime);

        TableColumn<VotingSubjectFX, Number> minGamesToVoteColumn = new TableColumn<>("Min games to vote ✏");
        minGamesToVoteColumn.setCellValueFactory(param -> param.getValue().minGamesToVoteProperty());
        setStringCellFactory(log, minGamesToVoteColumn);
        minGamesToVoteColumn.setEditable(true);
        minGamesToVoteColumn.getStyleClass().add("editable");
        minGamesToVoteColumn.setMinWidth(20);
        tableView.getColumns().add(minGamesToVoteColumn);
        minGamesToVoteColumn.setOnEditCommit(event -> {
            VotingSubjectFX rowValue = event.getRowValue();
            VotingSubject votingSubject = new VotingSubject();
            votingSubject.setId(rowValue.getId());
            votingSubject.setMinGamesToVote(event.getNewValue().intValue());
            votingService.update(votingSubject);
            refresh.run();
        });
        extractors.put(minGamesToVoteColumn, VotingSubjectFX::getMinGamesToVote);

        applyCopyContextMenus(tableView, extractors);
    }

    private static String Long2ShortenedStatusDescription(ModerationReportStatus status) {
        return switch (status) {
            case AWAITING -> "A";
            case PROCESSING -> "P";
            case COMPLETED -> "C";
            case DISCARDED -> "D";
        };
    }

    private static final Pattern URL_PATTERN = Pattern.compile("https?://\\S+");

    private static List<Node> buildLinkifiedTextNodes(String content, LocalPreferences localPreferences) {
        List<Node> nodes = new ArrayList<>();
        Matcher matcher = URL_PATTERN.matcher(content);
        int lastEnd = 0;
        while (matcher.find()) {
            if (matcher.start() > lastEnd) {
                nodes.add(plainDescriptionText(content.substring(lastEnd, matcher.start())));
            }
            String url = matcher.group();
            Hyperlink link = new Hyperlink(url);
            link.setFocusTraversable(false);
            link.setStyle("-fx-text-fill: #4ea3ff; -fx-underline: true; -fx-padding: 0; -fx-border-width: 0;");
            link.setOnAction(event -> openUrlInConfiguredBrowser(url, localPreferences));
            nodes.add(link);
            lastEnd = matcher.end();
        }
        if (lastEnd < content.length()) {
            nodes.add(plainDescriptionText(content.substring(lastEnd)));
        }
        return nodes;
    }

    private static double measureWrappedTextHeight(String content, double wrappingWidth) {
        Text measuringText = new Text(content);
        measuringText.setWrappingWidth(Math.max(1.0, wrappingWidth));
        return measuringText.getLayoutBounds().getHeight();
    }

    private static Text plainDescriptionText(String value) {
        Text text = new Text(value);
        text.setFill(Color.WHITE);
        return text;
    }

    private static void openUrlInConfiguredBrowser(String url, LocalPreferences localPreferences) {
        String browser = localPreferences == null ? null : String.valueOf(localPreferences.getUi().getBrowserComboBox());

        if (browser == null || "selectBrowser".equalsIgnoreCase(browser)) {
            browser = promptForBrowserSelection(localPreferences);
            if (browser == null) {
                return;
            }
        }

        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            log.warn("Refusing to open malformed URL: {}", url, e);
            return;
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            log.warn("Refusing to open URL with disallowed scheme: {}", url);
            return;
        }

        try {
            if (!GraphicsEnvironment.isHeadless() && Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(uri);
            } else {
                List<String> allowedBrowsers = Arrays.asList("chrome", "firefox", "Microsoft Edge", "edge", "msedge", "iexplore");
                String lowerBrowser = browser.toLowerCase();

                boolean isAllowed = allowedBrowsers.stream().anyMatch(allowed -> lowerBrowser.contains(allowed.toLowerCase()));

                if (!isAllowed) {
                    log.warn("Browser not in allow-list: {}", browser);
                    throw new SecurityException("Browser not permitted: " + browser);
                }

                ProcessBuilder pb;
                if ("Microsoft Edge".equalsIgnoreCase(browser)) {
                    pb = new ProcessBuilder("cmd", "/c", "start", "microsoft-edge:" + url);
                } else {
                    pb = new ProcessBuilder("cmd", "/c", "start", browser, url);
                }
                pb.start();
            }
        } catch (Exception e) {
            log.warn("Failed to open URL: {}", url, e);
        }
    }

    public static String promptForBrowserSelection(LocalPreferences localPreferences) {
        List<String> options = List.of("Firefox", "Chrome", "Opera", "Microsoft Edge");
        ChoiceDialog<String> dialog = new ChoiceDialog<>(options.getFirst(), options);
        dialog.setTitle("Browser Selection Required");
        dialog.setHeaderText("No Browser Selected");
        dialog.setContentText("Pick the browser to open links with. You can change this later in Settings.");
        return dialog.showAndWait().map(browser -> {
            if (localPreferences != null) {
                localPreferences.getUi().setBrowserComboBox(browser);
            }
            return browser;
        }).orElse(null);
    }

    public static void buildModerationReportTableView(
            TableView<ModerationReportFX> tableView,
            ObservableList<ModerationReportFX> items,
            Consumer<ModerationReportFX> onChatLog,
            @Nullable UserService userService,
            @Nullable UiService uiService,
            @Nullable LocalPreferences localPreferences
    ) {
        tableView.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        tableView.setItems(items);
        tableView.setEditable(true);
        HashMap<TableColumn<ModerationReportFX, ?>, Function<ModerationReportFX, ?>> extractors = new HashMap<>();

        TableColumn<ModerationReportFX, String> idColumn = new TableColumn<>("RID"); // Report ID
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        idColumn.setSortable(true);
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        tableView.getColumns().add(idColumn);
        tableView.getSortOrder().add(idColumn);
        idColumn.setSortType(TableColumn.SortType.DESCENDING);
        idColumn.setId("idColumn");
        tableView.sort();

        TableColumn<ModerationReportFX, ModerationReportStatus> statusColumn = new TableColumn<>("Status");
        statusColumn.setCellValueFactory(param -> param.getValue().reportStatusProperty());
        tableView.getColumns().add(statusColumn);
        statusColumn.setId("statusColumn");

        statusColumn.setCellFactory(param -> new TableCell<>() {
            @Override
            public void updateItem(ModerationReportStatus item, boolean empty) {
                super.updateItem(item, empty);

                if (isEmpty()) {
                    setText("");
                    setStyle("-fx-background-color: transparent;");
                } else {
                    switch (item) {
                        case AWAITING:
                            setStyle("-fx-background-color: #dcc414;");
                            break;
                        case DISCARDED:
                            setStyle("-fx-background-color: #9cabab;");
                            break;
                        case PROCESSING:
                            setStyle("-fx-background-color: rgba(56, 56, 255, 0.85);");
                            break;
                        case COMPLETED:
                            setStyle("-fx-background-color: #5aad58;");
                            break;
                    }

                    setText(Long2ShortenedStatusDescription(item));
                }
            }
        });

        extractors.put(statusColumn, ModerationReportFX::getReportStatus);

        TableColumn<ModerationReportFX, PlayerFX> reporterColumn = new TableColumn<>("Reporter");
        reporterColumn.setCellFactory(tableColumn -> ViewHelper.playerFXCellFactory(tableColumn, PlayerFX::getLogin));
        reporterColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(param.getValue().getReporter()));

        reporterColumn.setCellFactory(column -> {
            TableCell<ModerationReportFX, PlayerFX> cell = new TableCell<>() {
                @Override
                protected void updateItem(PlayerFX item, boolean empty) {
                    super.updateItem(item, empty);
                    if (!empty && item != null) {
                        setStyle(getBanColor(item));
                    }
                    setText(item == null ? "" : item.getLogin());
                }
            };
            if (userService != null) {
                installNoteTooltipAndMenu(cell, () -> {
                    PlayerFX player = cell.getItem();
                    return player != null ? List.of(player) : Collections.emptyList();
                }, userService, uiService);
            }
            return cell;
        });

        reporterColumn.setId("reporterColumn");

        tableView.getColumns().add(reporterColumn);
        extractors.put(reporterColumn, reportFx -> reportFx.getReporter().getRepresentation());

        TableColumn<ModerationReportFX, String> reportedUsersColumn = new TableColumn<>("Offender");
        reportedUsersColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(param.getValue().getReportedUsers().stream()
                        .map(PlayerFX::getLogin)
                        .collect(Collectors.joining("\n"))
                )
        );

        reportedUsersColumn.setCellFactory(column -> {
            TableCell<ModerationReportFX, String> cell = new TableCell<>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);

                    if (!empty && getTableRow() != null && getTableRow().getItem() != null) {
                        ModerationReportFX report = getTableRow().getItem();

                        boolean isTemporarilyBanned = report.getReportedUsers().stream()
                                .flatMap(user -> user.getBans().stream().reduce((first, second) -> second).stream())
                                .anyMatch(banInfo -> banInfo.getBanStatus() == BanStatus.BANNED
                                        && banInfo.getDuration() != BanDurationType.PERMANENT);

                        boolean expiredBans = report.getReportedUsers().stream()
                                .flatMap(user -> user.getBans().stream().reduce((first, second) -> second).stream())
                                .anyMatch(banInfo -> banInfo.getBanStatus() == BanStatus.EXPIRED
                                        || banInfo.getBanStatus() == BanStatus.DISABLED);

                        boolean permanentBan = report.getReportedUsers().stream()
                                .flatMap(user -> user.getBans().isEmpty() ? Stream.empty() : Stream.of(user.getBans().getLast()))
                                .anyMatch(banInfo -> banInfo.getLevel() == BanLevel.GLOBAL
                                        && banInfo.getBanStatus() == BanStatus.BANNED
                                        && banInfo.getDuration() == BanDurationType.PERMANENT);

                        setStyle("-fx-text-fill: white;");

                        if (permanentBan) {
                            setStyle("-fx-text-fill: red;");
                        } else if (expiredBans) {
                            setStyle("-fx-text-fill: lightgreen;");
                        } else if (isTemporarilyBanned) {
                            setStyle("-fx-text-fill: orange;");
                        }
                    }
                    setText(item);
                }
            };
            if (userService != null) {
                installNoteTooltipAndMenu(cell, () -> {
                    TableRow<ModerationReportFX> row = cell.getTableRow();
                    ModerationReportFX report = row != null ? row.getItem() : null;
                    return report != null ? new ArrayList<>(report.getReportedUsers()) : Collections.emptyList();
                }, userService, uiService);
            }
            return cell;
        });
        tableView.getColumns().add(reportedUsersColumn);
        reportedUsersColumn.setId("reportedUsersColumn");
        TableColumn<ModerationReportFX, String> reportDescriptionColumn = new TableColumn<>("Description");

        reportDescriptionColumn.setCellValueFactory(param -> param.getValue().reportDescriptionProperty());
        reportDescriptionColumn.setCellFactory(column -> {
            TableCell<ModerationReportFX, String> cell = new TableCell<>() {
                private final TextFlow textFlow = new TextFlow();

                {
                    setGraphic(textFlow);
                    setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                    column.widthProperty().addListener((obs, oldWidth, newWidth) -> refreshSizing());
                }

                private void refreshSizing() {
                    double wrapWidth = Math.max(20.0, column.getWidth() - 10.0);
                    textFlow.setPrefWidth(wrapWidth);
                    textFlow.setMaxWidth(wrapWidth);
                    String item = getItem();
                    if (!isEmpty() && item != null) {
                        setPrefHeight(measureWrappedTextHeight(item, wrapWidth) + 12.0);
                    } else {
                        setPrefHeight(Control.USE_COMPUTED_SIZE);
                    }
                    if (getTableRow() != null) {
                        getTableRow().requestLayout();
                    }
                }

                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    textFlow.getChildren().clear();
                    if (!empty && item != null) {
                        textFlow.getChildren().addAll(buildLinkifiedTextNodes(item, localPreferences));
                    }
                    refreshSizing();
                }
            };
            return cell;
        });
        reportDescriptionColumn.setId("reportDescriptionColumn");
        tableView.getColumns().add(reportDescriptionColumn);
        extractors.put(reportDescriptionColumn, ModerationReportFX::getReportDescription);

        TableColumn<ModerationReportFX, String> incidentTimeCodeColumn = new TableColumn<>("Incident Timecode");
        incidentTimeCodeColumn.setId("incidentTimeCodeColumn");
        incidentTimeCodeColumn.setCellValueFactory(param -> param.getValue().gameIncidentTimecodeProperty());
        tableView.getColumns().add(incidentTimeCodeColumn);
        extractors.put(incidentTimeCodeColumn, ModerationReportFX::getGameIncidentTimecode);

        TableColumn<ModerationReportFX, String> gameColumn = new TableColumn<>("Game ID");
        gameColumn.setCellValueFactory(o -> Bindings.createStringBinding(() -> {
            GameFX game = o.getValue().getGame();
            if (game == null) {
                return "";
            }
            return game.getId();
        }, o.getValue().gameProperty()));
        tableView.getColumns().add(gameColumn);
        extractors.put(gameColumn, reportFx -> reportFx.getGame() == null ? null : reportFx.getGame().getId());
        gameColumn.setId("gameColumn");

        /*if (onChatLog != null) {
            TableColumn<ModerationReportFX, ModerationReportFX> chatLogColumn = new TableColumn<>("Replay");
            chatLogColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(param.getValue()));
            chatLogColumn.setCellFactory(param -> new TableCell<>() {

                @Override
                protected void updateItem(ModerationReportFX item, boolean empty) {
                    super.updateItem(item, empty);
                    if (!empty && item != null && item.getGame() != null) {
                        Button button = new Button("Load chat log");
                        button.setOnMouseClicked(event -> onChatLog.accept(item));
                        setGraphic(button);
                        return;
                    }
                    setGraphic(null);
                }
            });
            chatLogColumn.setMinWidth(120);
            tableView.getColumns().add(chatLogColumn);
        }*/

        TableColumn<ModerationReportFX, String> privateNoteColumn = new TableColumn<>("Private Notice");
        privateNoteColumn.setId("privateNoteColumn");
        privateNoteColumn.setCellValueFactory(param -> param.getValue().moderatorPrivateNoteProperty());
        tableView.getColumns().add(privateNoteColumn);
        extractors.put(privateNoteColumn, ModerationReportFX::getModeratorPrivateNote);

        privateNoteColumn.setCellFactory(column -> {
            TableCell<ModerationReportFX, String> cell = new TableCell<>();
            Text text = new Text();
            cell.setGraphic(text);
            text.wrappingWidthProperty().bind(privateNoteColumn.widthProperty().subtract(5));
            text.textProperty().bind(cell.itemProperty());
            return cell;
        });

        TableColumn<ModerationReportFX, String> moderatorPrivateNoticeColumn = new TableColumn<>("Public Note");
        moderatorPrivateNoticeColumn.setId("moderatorPrivateNoticeColumn");
        moderatorPrivateNoticeColumn.setCellValueFactory(param -> param.getValue().moderatorNoticeProperty());
        tableView.getColumns().add(moderatorPrivateNoticeColumn);
        extractors.put(moderatorPrivateNoticeColumn, ModerationReportFX::getModeratorNotice);

        moderatorPrivateNoticeColumn.setCellFactory(column -> {
            TableCell<ModerationReportFX, String> cell = new TableCell<>();
            Text text = new Text();
            cell.setGraphic(text);
            text.wrappingWidthProperty().bind(moderatorPrivateNoticeColumn.widthProperty().subtract(5));
            text.textProperty().bind(cell.itemProperty());
            return cell;
        });

        TableColumn<ModerationReportFX, String> lastModeratorColumn = new TableColumn<>("Last Moderator");
        lastModeratorColumn.setCellValueFactory(o -> Bindings.createStringBinding(() -> {
            PlayerFX lastModerator = o.getValue().getLastModerator();
            if (lastModerator == null) {
                return "";
            }
            return lastModerator.getRepresentation();
        }, o.getValue().lastModeratorProperty()));
        lastModeratorColumn.setId("lastModeratorColumn");
        tableView.getColumns().add(lastModeratorColumn);
        extractors.put(lastModeratorColumn, reportFx -> reportFx.getLastModerator() == null ? null : reportFx.getLastModerator().getLogin());

        TableColumn<ModerationReportFX, OffsetDateTime> createTimeColumn = new TableColumn<>("Create time");
        createTimeColumn.setCellFactory(offsetDateTimeCellFactory(DT_DATETIME));

        createTimeColumn.setCellValueFactory(param -> param.getValue().createTimeProperty());
        createTimeColumn.setId("createTimeColumn");
        tableView.getColumns().add(createTimeColumn);
        extractors.put(createTimeColumn, ModerationReportFX::getCreateTime);

        applyCopyContextMenus(tableView, extractors);
    }

    public static void buildQuestionTable(TableView<VotingQuestionFX> tableView, VotingService votingService, Logger log, Runnable refresh) {
        tableView.setEditable(true);
        HashMap<TableColumn<VotingQuestionFX, ?>, Function<VotingQuestionFX, ?>> extractors = new HashMap<>();

        makeTableCopyable(tableView, true);

        TableColumn<VotingQuestionFX, String> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, VotingQuestionFX::getId);

        TableColumn<VotingQuestionFX, String> questionKeyColumn = new TableColumn<>("Question key ✏");
        questionKeyColumn.setCellValueFactory(param -> param.getValue().questionKeyProperty());
        questionKeyColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        questionKeyColumn.setEditable(true);
        questionKeyColumn.getStyleClass().add("editable");
        questionKeyColumn.setMinWidth(100);
        tableView.getColumns().add(questionKeyColumn);
        questionKeyColumn.setOnEditCommit(event -> {
            VotingQuestionFX rowValue = event.getRowValue();
            VotingQuestion votingQuestion = new VotingQuestion();
            votingQuestion.setId(rowValue.getId());
            votingQuestion.setQuestionKey(event.getNewValue());
            votingService.update(votingQuestion);
            refresh.run();
        });
        extractors.put(questionKeyColumn, VotingQuestionFX::getQuestionKey);

        TableColumn<VotingQuestionFX, String> questionColumn = new TableColumn<>("Question");
        questionColumn.setCellValueFactory(param -> param.getValue().questionProperty());
        questionColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        questionColumn.setEditable(false);
        questionColumn.setMinWidth(150);
        tableView.getColumns().add(questionColumn);
        extractors.put(questionColumn, VotingQuestionFX::getQuestion);

        TableColumn<VotingQuestionFX, String> descriptionKeyColumn = new TableColumn<>("Description key ✏");
        descriptionKeyColumn.setCellValueFactory(param -> param.getValue().descriptionKeyProperty());
        descriptionKeyColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        descriptionKeyColumn.setEditable(true);
        descriptionKeyColumn.getStyleClass().add("editable");
        descriptionKeyColumn.setMinWidth(100);
        tableView.getColumns().add(descriptionKeyColumn);
        descriptionKeyColumn.setOnEditCommit(event -> {
            VotingQuestionFX rowValue = event.getRowValue();
            VotingQuestion votingQuestion = new VotingQuestion();
            votingQuestion.setId(rowValue.getId());
            votingQuestion.setDescriptionKey(event.getNewValue());
            votingService.update(votingQuestion);
            refresh.run();
        });
        extractors.put(descriptionKeyColumn, VotingQuestionFX::getDescriptionKey);

        TableColumn<VotingQuestionFX, String> descriptionColumn = new TableColumn<>("Description");
        descriptionColumn.setCellValueFactory(param -> param.getValue().descriptionProperty());
        descriptionColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        descriptionColumn.setEditable(false);
        descriptionColumn.setMinWidth(150);
        tableView.getColumns().add(descriptionColumn);
        extractors.put(descriptionColumn, VotingQuestionFX::getDescription);

        TableColumn<VotingQuestionFX, Boolean> launchColumn = new TableColumn<>("Alternative Question");
        launchColumn.setCellValueFactory(param -> param.getValue().alternativeQuestionProperty());
        Callback<TableColumn<VotingQuestionFX, Boolean>, TableCell<VotingQuestionFX, Boolean>> value = CheckBoxTableCell.forTableColumn(launchColumn);
        launchColumn.setCellFactory(value);
        launchColumn.setEditable(false);
        launchColumn.setMinWidth(10);
        tableView.getColumns().add(launchColumn);

        TableColumn<VotingQuestionFX, String> winnersColumn = new TableColumn<>("Winners");
        winnersColumn.setCellValueFactory(param -> {
            ObservableList<VotingChoiceFX> winners = param.getValue().getWinners();
            String winnerString = winners.stream()
                    .map(VotingChoiceFX::toString)
                    .collect(Collectors.joining(", "));
            return new SimpleStringProperty(winnerString);
        });
        winnersColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        winnersColumn.setEditable(false);
        winnersColumn.setMinWidth(150);
        tableView.getColumns().add(winnersColumn);
        extractors.put(winnersColumn, votingQuestionFX -> votingQuestionFX.getWinners().stream()
                .map(VotingChoiceFX::toString)
                .collect(Collectors.joining(", ")));

        TableColumn<VotingQuestionFX, Number> maxAnswersColumn = new TableColumn<>("Max Answers");
        maxAnswersColumn.setCellValueFactory(param -> param.getValue().maxAnswersProperty());
        setStringCellFactory(log, maxAnswersColumn);
        maxAnswersColumn.setEditable(false);
        maxAnswersColumn.setMinWidth(60);
        tableView.getColumns().add(maxAnswersColumn);
        extractors.put(maxAnswersColumn, VotingQuestionFX::getMaxAnswers);

        TableColumn<VotingQuestionFX, String> subjectColumn = new TableColumn<>("Subject");
        subjectColumn.setCellValueFactory(param -> new SimpleStringProperty(param.getValue().getVotingSubject().toString()));
        subjectColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        subjectColumn.setEditable(false);
        subjectColumn.setMinWidth(150);
        tableView.getColumns().add(subjectColumn);
        extractors.put(subjectColumn, VotingQuestionFX::getVotingSubject);

        TableColumn<VotingQuestionFX, Number> numberAnswersColumn = new TableColumn<>("Number of answers");
        numberAnswersColumn.setCellValueFactory(param -> param.getValue().numberOfAnswersProperty());
        setStringCellFactory(log, numberAnswersColumn);
        numberAnswersColumn.setEditable(false);
        numberAnswersColumn.setMinWidth(100);
        tableView.getColumns().add(numberAnswersColumn);
        extractors.put(numberAnswersColumn, VotingQuestionFX::getNumberOfAnswers);


        Function<VotingQuestionFX, Float> averageOrdinalFunction = votingQuestionFX -> {
            int averageSum = 0;
            for (VotingChoiceFX choice : votingQuestionFX.getVotingChoices()) {
                averageSum += choice.getOrdinal() * choice.getNumberOfAnswers();
            }
            return (float) (averageSum) / votingQuestionFX.getNumberOfAnswers();
        };

        TableColumn<VotingQuestionFX, Float> averageOrdinalColumn = new TableColumn<>("Average ordinal for answers");
        averageOrdinalColumn.setCellValueFactory(param -> new SimpleObjectProperty<>(averageOrdinalFunction.apply(param.getValue())));
        averageOrdinalColumn.setEditable(false);
        averageOrdinalColumn.setMinWidth(170);
        tableView.getColumns().add(averageOrdinalColumn);
        extractors.put(averageOrdinalColumn, averageOrdinalFunction);

        applyCopyContextMenus(tableView, extractors);
    }

    private static void setStringCellFactory(Logger log, TableColumn<?, Number> minGamesToVoteColumn) {
        minGamesToVoteColumn.setCellFactory(TextAreaTableCell.forTableColumn(new StringConverter<Number>() {
            @Override
            public String toString(Number object) {
                return String.valueOf(object);
            }

            @Override
            public Number fromString(String string) {
                try {
                    return Integer.parseInt(string);
                } catch (Exception e) {
                    log.error("Error parsing integer", e);
                }
                return 0;
            }
        }));
    }

    public static void buildChoiceTable(TableView<VotingChoiceFX> tableView, VotingService votingService, Logger log, Runnable refresh) {
        tableView.setEditable(true);
        makeTableCopyable(tableView, true);
        HashMap<TableColumn<VotingChoiceFX, ?>, Function<VotingChoiceFX, ?>> extractors = new HashMap<>();

        TableColumn<VotingChoiceFX, String> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(o -> o.getValue().idProperty());
        idColumn.setComparator(Comparator.comparingInt(Integer::parseInt));
        tableView.getColumns().add(idColumn);
        extractors.put(idColumn, VotingChoiceFX::getId);

        TableColumn<VotingChoiceFX, String> choiceKeyColumn = new TableColumn<>("Choice key ✏");
        choiceKeyColumn.setCellValueFactory(param -> param.getValue().choiceTextKeyProperty());
        choiceKeyColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        choiceKeyColumn.setEditable(true);
        choiceKeyColumn.getStyleClass().add("editable");
        choiceKeyColumn.setMinWidth(100);
        tableView.getColumns().add(choiceKeyColumn);
        choiceKeyColumn.setOnEditCommit(event -> {
            VotingChoiceFX rowValue = event.getRowValue();
            VotingChoice votingChoice = new VotingChoice();
            votingChoice.setId(rowValue.getId());
            votingChoice.setChoiceTextKey(event.getNewValue());
            votingService.update(votingChoice);
            refresh.run();
        });
        extractors.put(choiceKeyColumn, VotingChoiceFX::getChoiceTextKey);

        TableColumn<VotingChoiceFX, String> choiceColumn = new TableColumn<>("Choice");
        choiceColumn.setCellValueFactory(param -> param.getValue().choiceTextProperty());
        choiceColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        choiceColumn.setEditable(false);
        choiceColumn.setMinWidth(150);
        tableView.getColumns().add(choiceColumn);
        extractors.put(choiceColumn, VotingChoiceFX::getChoiceText);

        TableColumn<VotingChoiceFX, String> descriptionKeyColumn = new TableColumn<>("Description key ✏");
        descriptionKeyColumn.setCellValueFactory(param -> param.getValue().descriptionKeyProperty());
        descriptionKeyColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        descriptionKeyColumn.setEditable(true);
        descriptionKeyColumn.getStyleClass().add("editable");
        descriptionKeyColumn.setMinWidth(100);
        tableView.getColumns().add(descriptionKeyColumn);
        descriptionKeyColumn.setOnEditCommit(event -> {
            VotingChoiceFX rowValue = event.getRowValue();
            VotingChoice votingChoice = new VotingChoice();
            votingChoice.setId(rowValue.getId());
            votingChoice.setDescriptionKey(event.getNewValue());
            votingService.update(votingChoice);
            refresh.run();
        });
        extractors.put(descriptionKeyColumn, VotingChoiceFX::getDescriptionKey);

        TableColumn<VotingChoiceFX, String> descriptionColumn = new TableColumn<>("Description");
        descriptionColumn.setCellValueFactory(param -> param.getValue().descriptionProperty());
        descriptionColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        descriptionColumn.setEditable(false);
        descriptionColumn.setMinWidth(150);
        tableView.getColumns().add(descriptionColumn);
        extractors.put(descriptionColumn, VotingChoiceFX::getDescription);

        TableColumn<VotingChoiceFX, Number> numberAnswersColumn = new TableColumn<>("Number of answers");
        numberAnswersColumn.setCellValueFactory(param -> param.getValue().numberOfAnswersProperty());
        setStringCellFactory(log, numberAnswersColumn);
        numberAnswersColumn.setEditable(false);
        numberAnswersColumn.setMinWidth(100);
        tableView.getColumns().add(numberAnswersColumn);
        extractors.put(numberAnswersColumn, VotingChoiceFX::getNumberOfAnswers);

        TableColumn<VotingChoiceFX, Number> ordinalColumn = new TableColumn<>("Ordinal");
        ordinalColumn.setCellValueFactory(param -> param.getValue().ordinalProperty());
        setStringCellFactory(log, ordinalColumn);
        ordinalColumn.setEditable(false);
        ordinalColumn.setMinWidth(100);
        tableView.getColumns().add(ordinalColumn);

        TableColumn<VotingChoiceFX, String> questionColumn = new TableColumn<>("Question");
        questionColumn.setCellValueFactory(param -> new SimpleStringProperty(param.getValue().getVotingQuestion().toString()));
        questionColumn.setCellFactory(TextAreaTableCell.forTableColumn());
        questionColumn.setEditable(false);
        questionColumn.setMinWidth(150);
        tableView.getColumns().add(questionColumn);
        extractors.put(questionColumn, VotingChoiceFX::getVotingQuestion);

        applyCopyContextMenus(tableView, extractors);
    }

    public static boolean confirmDialog(String title, String detail) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setContentText(detail);

        Optional<ButtonType> result = alert.showAndWait();
        return result.map(buttonType -> buttonType == ButtonType.OK).orElse(false);
    }

    public static void errorDialog(String title, String detail) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setContentText(detail);
        alert.showAndWait();
    }

    public static void exceptionDialog(String title, String detail, Throwable throwable, Optional<String> url) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setContentText(detail);

        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        throwable.printStackTrace(printWriter);
        String exceptionText = stringWriter.toString();

        Label label = new Label("The stacktrace was:");
        TextArea textArea = new TextArea(exceptionText);
        textArea.setEditable(false);
        textArea.setWrapText(true);

        textArea.setMaxWidth(Double.MAX_VALUE);
        textArea.setMaxHeight(Double.MAX_VALUE);
        GridPane.setVgrow(textArea, Priority.ALWAYS);
        GridPane.setHgrow(textArea, Priority.ALWAYS);

        GridPane expandableContent = new GridPane();
        expandableContent.setMaxWidth(Double.MAX_VALUE);
        expandableContent.add(label, 0, 0);
        expandableContent.add(textArea, 0, 1);

        alert.getDialogPane().setExpandableContent(expandableContent);

        url.ifPresent(s -> textArea.setText(textArea.getText() + "\n\nThe called url was:\n" + s));

        alert.showAndWait();
    }

    @SuppressWarnings("rawtypes")
    public static void copySelectionToClipboard(final TableView<?> table) {
        final Set<Integer> rows = new TreeSet<>();
        for (final TablePosition tablePosition : table.getSelectionModel().getSelectedCells()) {
            rows.add(tablePosition.getRow());
        }
        final StringBuilder strb = new StringBuilder();
        boolean firstRow = true;
        for (final Integer row : rows) {
            if (!firstRow) {
                strb.append('\n');
            }
            firstRow = false;
            boolean firstCol = true;
            for (final TableColumn<?, ?> column : table.getColumns()) {
                if (!firstCol) {
                    strb.append('\t');
                }
                firstCol = false;
                final Object cellData = column.getCellData(row);
                strb.append(cellData == null ? "" : cellData.toString());
            }
        }
        final ClipboardContent clipboardContent = new ClipboardContent();
        clipboardContent.putString(strb.toString());
        Clipboard.getSystemClipboard().setContent(clipboardContent);
    }

    public static void makeTableCopyable(final TableView<?> table, boolean allowControllC) {
        if (allowControllC) {
            final KeyCodeCombination keyCodeCopy = new KeyCodeCombination(KeyCode.C, KeyCombination.CONTROL_ANY);
            table.setOnKeyPressed(event -> {
                if (keyCodeCopy.match(event)) {
                    copySelectionToClipboard(table);
                }
            });
        }
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        MenuItem item = new MenuItem("Copy Everything");
        item.setOnAction(event ->
                copySelectionToClipboard(table));
        ContextMenu menu = table.getContextMenu() == null ? new ContextMenu() : table.getContextMenu();
        menu.getItems().add(item);
        table.setContextMenu(menu);
    }

    private static String getBanColor(PlayerFX player) {
        String color = "-fx-text-fill: white;";

        Optional<BanInfoFX> mostRecentBan = player.getBans().stream()
                .reduce((first, second) -> second);

        if (mostRecentBan.isPresent()) {
            BanInfoFX banInfo = mostRecentBan.get();

            if (banInfo.getBanStatus() == BanStatus.BANNED) {
                if (banInfo.getDuration() != BanDurationType.PERMANENT) {
                    color = "-fx-text-fill: orange;";
                } else if (banInfo.getLevel() == BanLevel.GLOBAL) {
                    color = "-fx-text-fill: red;";
                }
            } else if (banInfo.getBanStatus() == BanStatus.EXPIRED || banInfo.getBanStatus() == BanStatus.DISABLED) {
                color = "-fx-text-fill: lightgreen;";
            }
        }

        return color;
    }

    public static void ensureColumnIds(TableView<?> tableView) {
        tableView.getColumns().forEach(col -> {
            if (col.getId() == null || col.getId().isEmpty()) {
                col.setId(col.getText().replaceAll("\\s+", ""));
            }
        });
    }

    public static void saveColumnLayout(TableView<?> tableView, java.util.Map<String, Double> widths, List<String> order) {
        if (tableView == null || widths == null || order == null) return;
        widths.clear();
        order.clear();
        for (TableColumn<?, ?> column : tableView.getColumns()) {
            saveColumnLayoutRecursive(column, widths, order);
        }
    }

    private static void saveColumnLayoutRecursive(TableColumn<?, ?> column, java.util.Map<String, Double> widths, List<String> order) {
        if (column.getId() != null && !column.getId().isEmpty()) {
            widths.put(column.getId(), column.getWidth());
            order.add(column.getId());
        }
        for (TableColumn<?, ?> sub : column.getColumns()) {
            saveColumnLayoutRecursive(sub, widths, order);
        }
    }

    public static void loadColumnLayout(TableView<?> tableView, java.util.Map<String, Double> widths, List<String> order) {
        if (tableView == null) return;
        if (order != null && !order.isEmpty()) {
            tableView.getColumns().sort(Comparator.comparingInt(col -> {
                int idx = order.indexOf(col.getId());
                return idx >= 0 ? idx : Integer.MAX_VALUE;
            }));
        }
        if (widths != null) {
            for (TableColumn<?, ?> column : tableView.getColumns()) {
                if (column.getId() != null && widths.containsKey(column.getId())) {
                    if (column.prefWidthProperty().isBound()) {
                        column.prefWidthProperty().unbind();
                    }
                    column.setPrefWidth(widths.get(column.getId()));
                }
            }
        }
    }

}
