package иркут.совместимость.javafx;
import иркут.интерфейс.*;
import иркут.цвета.Цвет;
import иркут.рантайм.IrkutMetadata;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.ContextMenuEvent;
import javafx.event.EventHandler;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import java.util.*;

public final class ОкноJavaFX implements AutoCloseable {
    private final Интерфейс model;private final Stage stage;private final IdentityHashMap<Элемент,Node> nodes=new IdentityHashMap<>();private final IdentityHashMap<ИзображениеИнтерфейса,Long> images=new IdentityHashMap<>();private final IdentityHashMap<Элемент,List<Подписка>> subscriptions=new IdentityHashMap<>();private final IdentityHashMap<Вкладка,Tab> tabs=new IdentityHashMap<>();private final IdentityHashMap<Дерево,УзелДерева> treeRoots=new IdentityHashMap<>();private final IdentityHashMap<ПунктМеню,MenuItem> menuItems=new IdentityHashMap<>();private Parent preview;
    private Подписка themeSubscription;
    private ContextMenu contextPopup;
    private final Object elementKey=new Object();
    private final EventHandler<KeyEvent> shortcutHandler=this::shortcut;
    private final EventHandler<ContextMenuEvent> contextHandler=this::context;
    private boolean syncing,closed,queued;private double oldWidth,oldHeight;
    ОкноJavaFX(Интерфейс model){this(model,false);}
    ОкноJavaFX(Интерфейс model,boolean embedded){thread();this.model=Objects.requireNonNull(model);stage=embedded?null:new Stage();oldWidth=model.ширина();oldHeight=model.высота();syncing=true;try{preview=(Parent)render(model.корень(),Collections.newSetFromMap(new IdentityHashMap<>()));}finally{syncing=false;}preview.addEventFilter(KeyEvent.KEY_PRESSED,shortcutHandler);
        preview.addEventFilter(ContextMenuEvent.CONTEXT_MENU_REQUESTED,contextHandler);
        themeSubscription=model.свойство_темы().наблюдать(x->schedule());
        if(stage!=null){stage.setScene(new Scene(preview,oldWidth,oldHeight));stage.setTitle(model.заголовок());stage.setResizable(model.изменяемый_размер());stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN,e->dispose());stage.show();}}
    Parent preview(){live();return preview;}
    private void dispose(){closed=true;if(contextPopup!=null){contextPopup.hide();contextPopup=null;}if(themeSubscription!=null)themeSubscription.отключить();if(preview!=null){preview.removeEventFilter(KeyEvent.KEY_PRESSED,shortcutHandler);preview.removeEventFilter(ContextMenuEvent.CONTEXT_MENU_REQUESTED,contextHandler);}for(Node node:nodes.values())node.getProperties().remove(elementKey);for(var list:subscriptions.values())for(var p:list)p.отключить();subscriptions.clear();nodes.clear();images.clear();tabs.clear();treeRoots.clear();menuItems.clear();}
    private void schedule(){thread();if(closed||syncing||queued)return;queued=true;Platform.runLater(()->{queued=false;if(!closed)обновить();});}
    private void watch(Элемент e){if(subscriptions.containsKey(e))return;List<Подписка> a=new ArrayList<>();a.add(e.свойство_видимости().наблюдать(x->schedule()));a.add(e.свойство_доступности().наблюдать(x->schedule()));if(e instanceof КнопкаКоманды b){a.add(b.команда().свойство_текста().наблюдать(x->schedule()));a.add(b.команда().свойство_доступности().наблюдать(x->schedule()));}if(e instanceof РазделяемаяПанель p)a.add(p.свойство_положения().наблюдать(x->schedule()));if(e instanceof Надпись l)a.add(l.свойство_текста().наблюдать(x->schedule()));if(e instanceof Кнопка b)a.add(b.свойство_текста().наблюдать(x->schedule()));if(e instanceof ПолеТекста t)a.add(t.свойство_текста().наблюдать(x->schedule()));if(e instanceof Флажок f){a.add(f.свойство_текста().наблюдать(x->schedule()));a.add(f.свойство_отметки().наблюдать(x->schedule()));}if(e instanceof Ползунок p)a.add(p.свойство_значения().наблюдать(x->schedule()));if(e instanceof ПолосаПрогресса p)a.add(p.свойство_значения().наблюдать(x->schedule()));if(e instanceof СписокВыбора p){a.add(p.свойство_индекса().наблюдать(x->schedule()));a.add(p.свойство_вариантов().наблюдать(x->schedule()));}if(e instanceof ПанельВкладок p)a.add(p.свойство_индекса().наблюдать(x->schedule()));if(e instanceof Таблица p){a.add(p.свойство_индекса().наблюдать(x->schedule()));a.add(p.свойство_строк().наблюдать(x->schedule()));}if(e instanceof Дерево p)a.add(p.свойство_пути().наблюдать(x->schedule()));subscriptions.put(e,a);}
    private static void thread(){if(!Platform.isFxApplicationThread())throw new IllegalStateException("Требуется поток JavaFX");}
    private void live(){thread();if(closed)throw new IllegalStateException("Окно закрыто");}
    private void event(Runnable action){if(syncing||closed)return;try{action.run();}finally{if(!closed)обновить();}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Интерфейс интерфейс(){return model;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Stage в_Stage(){live();if(stage==null)throw new IllegalStateException("Встроенное отображение");return stage;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Node в_Node(Элемент e){live();Node n=nodes.get(e);if(n==null)throw new NoSuchElementException("Элемент не отображается");return n;}
    public boolean открыто(){thread();return !closed&&(stage==null||stage.isShowing());}
    public void закрыть(){thread();if(!closed){if(stage==null)dispose();else stage.close();}}
    @Override public void close(){закрыть();}
    public void обновить(){live();if(syncing)return;syncing=true;try{Set<Элемент> visited=Collections.newSetFromMap(new IdentityHashMap<>());render(model.корень(),visited);nodes.entrySet().removeIf(x->{if(visited.contains(x.getKey()))return false;x.getValue().getProperties().remove(elementKey);return true;});images.keySet().removeIf(x->!visited.contains(x));tabs.keySet().removeIf(x->!visited.contains(x));treeRoots.keySet().removeIf(x->!visited.contains(x));subscriptions.entrySet().removeIf(x->{if(visited.contains(x.getKey()))return false;for(var p:x.getValue())p.отключить();return true;});Set<ПунктМеню> liveMenus=Collections.newSetFromMap(new IdentityHashMap<>());for(Элемент e:visited)if(e instanceof СтрокаМеню b)for(Меню m:b.меню())collectMenu(m,liveMenus);menuItems.keySet().removeIf(x->!liveMenus.contains(x));if(stage==null)return;stage.setTitle(model.заголовок());stage.setResizable(model.изменяемый_размер());if(oldWidth!=model.ширина()){stage.setWidth(stage.getWidth()+model.ширина()-stage.getScene().getWidth());oldWidth=model.ширина();}if(oldHeight!=model.высота()){stage.setHeight(stage.getHeight()+model.высота()-stage.getScene().getHeight());oldHeight=model.высота();}}finally{syncing=false;}}
    private void shortcut(KeyEvent e){
        if(closed||syncing||e.isConsumed()||e.getCode()==KeyCode.ALT_GRAPH)return;
        var k=ВводJavaFX.клавиша(e.getCode());
        if(k==иркут.ввод.Клавиша.НЕИЗВЕСТНАЯ||k==иркут.ввод.Клавиша.КОНТРОЛЬ||k==иркут.ввод.Клавиша.СДВИГ||k==иркут.ввод.Клавиша.АЛЬТ||k==иркут.ввод.Клавиша.МЕТА)return;
        var chord=new ГорячаяКлавиша(k,e.isControlDown(),e.isShiftDown(),e.isAltDown(),e.isMetaDown());
        if(!model.горячие_клавиши().содержит(chord))return;
        event(()->{if(model.корень().активен()&&model.горячие_клавиши().выполнить(chord))e.consume();});
    }
    private void context(ContextMenuEvent event){
        if(closed||syncing||event.isConsumed())return;
        Node node=event.getTarget() instanceof Node n?n:null;
        while(node!=null){
            Object item=node.getProperties().get(elementKey);
            if(item instanceof Элемент element&&element.контекстное_меню().количество()>0){
                if(!element.активен())return;
                if(contextPopup!=null)contextPopup.hide();
                ContextMenu popup=new ContextMenu(); contextPopup=popup;
                List<Подписка> popupSubscriptions=new ArrayList<>();
                for(var cmd:element.контекстное_меню().команды()){
                    MenuItem m=new MenuItem(cmd.текст());m.setDisable(!cmd.доступна());
                    popupSubscriptions.add(cmd.свойство_текста().наблюдать(m::setText));popupSubscriptions.add(cmd.свойство_доступности().наблюдать(v->m.setDisable(!v)));
                    m.setOnAction(x->event(()->{if(element.активен()&&nodes.containsKey(element)&&element.контекстное_меню().команды().contains(cmd))cmd.выполнить();}));
                    popup.getItems().add(m);
                }
                popup.setOnHidden(x->{for(var sub:popupSubscriptions)sub.отключить();popupSubscriptions.clear();if(contextPopup==popup)contextPopup=null;});
                try{popup.show(node,event.getScreenX(),event.getScreenY());}catch(RuntimeException ex){for(var sub:popupSubscriptions)sub.отключить();popupSubscriptions.clear();contextPopup=null;throw ex;}event.consume();return;
            }
            if(node==preview)break;node=node.getParent();
        }
    }
    private static String themeCss(ТемаИнтерфейса t){
        if(t.системная())return "";
        return "-fx-base:"+css(t.фон())+";-fx-background:"+css(t.фон())+";-fx-control-inner-background:"+css(t.фон())+";-fx-accent:"+css(t.акцент())+";-fx-focus-color:"+css(t.акцент())+";-fx-text-base-color:"+css(t.цвет_текста())+";-fx-text-inner-color:"+css(t.цвет_текста())+";-fx-text-background-color:"+css(t.цвет_текста())+";";
    }
    private static Pos pos(Выравнивание a){return switch(a){case СВЕРХУ_СЛЕВА->Pos.TOP_LEFT;case СВЕРХУ->Pos.TOP_CENTER;case СВЕРХУ_СПРАВА->Pos.TOP_RIGHT;case СЛЕВА->Pos.CENTER_LEFT;case ЦЕНТР->Pos.CENTER;case СПРАВА->Pos.CENTER_RIGHT;case СНИЗУ_СЛЕВА->Pos.BOTTOM_LEFT;case СНИЗУ->Pos.BOTTOM_CENTER;case СНИЗУ_СПРАВА->Pos.BOTTOM_RIGHT;};}
    private static String css(Цвет c){return "rgba("+c.красный()+","+c.зелёный()+","+c.синий()+","+(c.альфа()/255d)+")";}
    private static String style(Стиль s){return "-fx-background-color:"+css(s.фон())+";-fx-text-fill:"+css(s.цвет_текста())+";-fx-border-color:"+css(s.цвет_границы())+";-fx-border-width:"+s.толщина_границы()+";-fx-background-radius:"+s.скругление()+";-fx-border-radius:"+s.скругление()+";-fx-padding:"+s.отступ()+";-fx-font-size:"+s.размер_шрифта()+"px;-fx-font-weight:"+(s.жирный()?"bold":"normal")+";";}
    private Node make(Элемент e){
        if(e instanceof КнопкаКоманды b){Button n=new Button();n.setOnAction(x->event(b::нажать));return n;}
        if(e instanceof ПанельИнструментов)return new ToolBar();
        if(e instanceof РазделяемаяПанель)return new SplitPane();
        if(e instanceof ПанельВкладок t){TabPane n=new TabPane();n.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);n.getSelectionModel().selectedItemProperty().addListener((o,a,b)->event(()->t.выбрать(b==null?-1:t.элементы().indexOf((Элемент)b.getUserData()))));return n;}
        if(e instanceof Прокрутка p){ScrollPane n=new ScrollPane();n.hvalueProperty().addListener((o,a,b)->{if(!syncing&&!closed)p.положение(b.doubleValue(),p.вертикаль());});n.vvalueProperty().addListener((o,a,b)->{if(!syncing&&!closed)p.положение(p.горизонталь(),b.doubleValue());});return n;}
        if(e instanceof СтрокаМеню)return new MenuBar();
        if(e instanceof Таблица t){TableView<List<String>> n=new TableView<>();n.getSelectionModel().selectedIndexProperty().addListener((o,a,b)->event(()->t.выбрать(b.intValue())));return n;}
        if(e instanceof Дерево t){TreeView<String> n=new TreeView<>();n.getSelectionModel().selectedItemProperty().addListener((o,a,b)->event(()->t.выбрать(treePath(b))));return n;}
        if(e instanceof МногострочноеПоле t){TextArea n=new TextArea();n.textProperty().addListener((o,a,b)->event(()->t.ввести(b)));n.setOnKeyPressed(x->{if(x.isControlDown()&&x.getCode()==javafx.scene.input.KeyCode.ENTER){event(t::подтвердить);x.consume();}});return n;}
        if(e instanceof ПарольноеПоле t){PasswordField n=new PasswordField();n.textProperty().addListener((o,a,b)->event(()->t.ввести(b)));n.setOnAction(x->event(t::подтвердить));return n;}
        if(e instanceof Контейнер c)return switch(c.компоновка()){case ВЕРТИКАЛЬНАЯ->new VBox();case ГОРИЗОНТАЛЬНАЯ->new HBox();case СЕТКА->new GridPane();case СЛОИ->new StackPane();};
        if(e instanceof Надпись)return new Label();
        if(e instanceof Кнопка b){Button n=new Button();n.setOnAction(x->event(b::нажать));return n;}
        if(e instanceof ПолеТекста t){TextField n=new TextField();n.textProperty().addListener((o,a,b)->event(()->t.ввести(b)));n.setOnAction(x->event(t::подтвердить));return n;}
        if(e instanceof Флажок f){CheckBox n=new CheckBox();n.setOnAction(x->event(()->f.выбрать(n.isSelected())));return n;}
        if(e instanceof Ползунок s){Slider n=new Slider(s.минимум(),s.максимум(),s.значение());n.valueProperty().addListener((o,a,b)->event(()->s.переместить(b.doubleValue())));return n;}
        if(e instanceof СписокВыбора s){ComboBox<String> n=new ComboBox<>();n.getSelectionModel().selectedIndexProperty().addListener((o,a,b)->event(()->s.выбрать(b.intValue())));return n;}
        if(e instanceof ПолосаПрогресса)return new ProgressBar();
        if(e instanceof Разделитель)return new Separator();
        if(e instanceof ИзображениеИнтерфейса)return new ImageView();
        throw new IllegalArgumentException("Неподдерживаемый тип интерфейса: "+e.getClass().getName());
    }
    @SuppressWarnings("unchecked") private Node render(Элемент e,Set<Элемент> seen){
        if(!seen.add(e))throw new IllegalStateException("Повтор элемента");Node n=nodes.computeIfAbsent(e,this::make);n.getProperties().put(elementKey,e);watch(e);n.setId(e.имя().isEmpty()?null:e.имя());n.setVisible(e.видим());n.setManaged(e.видим());n.setDisable(!e.доступен()||(e instanceof КнопкаКоманды b&&!b.команда().доступна()));
        ТемаИнтерфейса theme=model.тема();Стиль effective=theme.стиль_элемента(e);
        n.setStyle((e==model.корень()?themeCss(theme):"")+(e.задан_стиль()||theme.имеет_правило(e)?style(effective):""));
        if(n instanceof Region region){region.setPrefWidth(e.ширина());region.setPrefHeight(e.высота());}
        if(n instanceof Control c){String hint=e.подсказка();if(hint.isEmpty())c.setTooltip(null);else if(c.getTooltip()==null)c.setTooltip(new Tooltip(hint));else c.getTooltip().setText(hint);}
        if(e instanceof КнопкаКоманды p){((Button)n).setText(p.команда().текст());}
        else if(e instanceof ПанельИнструментов p){ToolBar x=(ToolBar)n;x.setOrientation(p.вертикальная()?Orientation.VERTICAL:Orientation.HORIZONTAL);List<Node> list=new ArrayList<>();for(var child:p.элементы()){Node z=render(child,seen);if(child.видим())list.add(z);}if(!x.getItems().equals(list))x.getItems().setAll(list);}
        else if(e instanceof РазделяемаяПанель p){SplitPane x=(SplitPane)n;x.setOrientation(p.вертикальная()?Orientation.VERTICAL:Orientation.HORIZONTAL);List<Node> list=new ArrayList<>();for(var child:p.элементы()){Node z=render(child,seen);if(child.видим())list.add(z);}if(!x.getItems().equals(list)){x.getItems().setAll(list);for(var divider:x.getDividers())divider.positionProperty().addListener((o,a,b)->{if(!syncing&&!closed&&x.getDividers().contains(divider))p.положение(b.doubleValue());});}if(x.getDividers().size()==1&&Math.abs(x.getDividerPositions()[0]-p.положение())>1e-8)x.setDividerPosition(0,p.положение());}
        else if(e instanceof ПанельВкладок p){TabPane x=(TabPane)n;ArrayList<Tab> list=new ArrayList<>();for(Элемент child:p.элементы()){Вкладка v=(Вкладка)child;Node content=render(v,seen);Tab tab=tabs.computeIfAbsent(v,k->{Tab z=new Tab();z.setUserData(v);z.setClosable(false);return z;});tab.setText(v.заголовок());tab.setDisable(!v.доступен());if(tab.getContent()!=content)tab.setContent(content);if(v.видим())list.add(tab);}if(!x.getTabs().equals(list))x.getTabs().setAll(list);Tab selected=p.индекс()<0?null:tabs.get((Вкладка)p.элемент(p.индекс()));if(selected==null||!list.contains(selected))x.getSelectionModel().clearSelection();else if(x.getSelectionModel().getSelectedItem()!=selected)x.getSelectionModel().select(selected);}
        else if(e instanceof Прокрутка p){ScrollPane x=(ScrollPane)n;Node content=p.количество()==0?null:render(p.элемент(0),seen);if(x.getContent()!=content)x.setContent(content);x.setFitToWidth(p.по_ширине());x.setFitToHeight(p.по_высоте());x.setHvalue(p.горизонталь());x.setVvalue(p.вертикаль());}
        else if(e instanceof СтрокаМеню p){MenuBar x=(MenuBar)n;List<Menu> list=p.меню().stream().map(m->(Menu)renderMenu(m,p)).toList();if(!x.getMenus().equals(list))x.getMenus().setAll(list);}
        else if(e instanceof Таблица p){renderTable(p,(TableView<List<String>>)n);}
        else if(e instanceof Дерево p){TreeView<String> x=(TreeView<String>)n;if(treeRoots.get(p)!=p.корень()){x.setRoot(treeItem(p.корень()));x.getRoot().setExpanded(true);treeRoots.put(p,p.корень());}if(!treePath(x.getSelectionModel().getSelectedItem()).equals(p.путь())){if(p.путь().equals("-"))x.getSelectionModel().clearSelection();else{TreeItem<String> item=x.getRoot();if(!p.путь().isEmpty())for(String k:p.путь().split("/")){item.setExpanded(true);item=item.getChildren().get(Integer.parseInt(k));}x.getSelectionModel().select(item);}}}
        else if(e instanceof Контейнер c){Pane pane=(Pane)n;Стиль s=effective;Pos align=pos(s.выравнивание());if(pane instanceof VBox box){box.setSpacing(s.интервал());box.setAlignment(align);}else if(pane instanceof HBox box){box.setSpacing(s.интервал());box.setAlignment(align);}else if(pane instanceof GridPane grid){grid.setHgap(s.интервал());grid.setVgap(s.интервал());grid.setAlignment(align);}else if(pane instanceof StackPane box)box.setAlignment(align);ArrayList<Node> children=new ArrayList<>();int i=0;for(Элемент child:c.элементы()){Node node=render(child,seen);if(pane instanceof GridPane){GridPane.setColumnIndex(node,i%c.столбцы());GridPane.setRowIndex(node,i/c.столбцы());}else{GridPane.setColumnIndex(node,null);GridPane.setRowIndex(node,null);}children.add(node);i++;}if(!pane.getChildren().equals(children))pane.getChildren().setAll(children);}
        else if(e instanceof Надпись l){Label x=(Label)n;x.setText(l.текст());x.setWrapText(l.перенос_строк());}
        else if(e instanceof Кнопка b)((Button)n).setText(b.текст());
        else if(e instanceof ПолеТекста t){TextInputControl x=(TextInputControl)n;if(!x.getText().equals(t.текст()))x.setText(t.текст());x.setPromptText(t.приглашение());x.setEditable(t.редактируемое());if(t instanceof МногострочноеПоле m){TextArea z=(TextArea)x;z.setWrapText(m.перенос_строк());z.setPrefRowCount(m.строки());}}
        else if(e instanceof Флажок f){CheckBox x=(CheckBox)n;x.setText(f.текст());x.setSelected(f.отмечен());}
        else if(e instanceof Ползунок s)((Slider)n).setValue(s.значение());
        else if(e instanceof СписокВыбора s){ComboBox<String> x=(ComboBox<String>)n;if(!x.getItems().equals(s.варианты()))x.getItems().setAll(s.варианты());if(x.getSelectionModel().getSelectedIndex()!=s.индекс()){if(s.индекс()<0)x.getSelectionModel().clearSelection();else x.getSelectionModel().select(s.индекс());}}
        else if(e instanceof ПолосаПрогресса p)((ProgressBar)n).setProgress(p.значение());
        else if(e instanceof Разделитель s)((Separator)n).setOrientation(s.вертикальный()?Orientation.VERTICAL:Orientation.HORIZONTAL);
        else if(e instanceof ИзображениеИнтерфейса p){ImageView x=(ImageView)n;if(!Objects.equals(images.get(p),p.версия())){x.setImage(ИзображениеJavaFX.в_javafx(p.изображение()));images.put(p,p.версия());}x.setPreserveRatio(p.сохранять_пропорции());x.setFitWidth(Math.max(0,p.ширина()));x.setFitHeight(Math.max(0,p.высота()));}
        return n;
    }
    private static void collectMenu(ПунктМеню p,Set<ПунктМеню> seen){seen.add(p);if(p instanceof Меню m)for(var item:m.пункты())collectMenu(item,seen);}
    private MenuItem renderMenu(ПунктМеню p,СтрокаМеню owner){MenuItem item=menuItems.computeIfAbsent(p,k->{if(p instanceof Меню)return new Menu();if(p.разделительный())return new SeparatorMenuItem();MenuItem x=p.переключаемый()?new CheckMenuItem():new MenuItem();x.setOnAction(e->event(()->{if(owner.активен())p.нажать();}));return x;});if(!(p instanceof Меню)&&!p.разделительный())item.setOnAction(e->event(()->{if(owner.активен())p.нажать();}));item.setText(p.текст());item.setDisable(!p.доступен());if(item instanceof CheckMenuItem c)c.setSelected(p.отмечен());if(p instanceof Меню m){Menu x=(Menu)item;List<MenuItem> list=m.пункты().stream().map(k->renderMenu(k,owner)).toList();if(!x.getItems().equals(list))x.getItems().setAll(list);}return item;}
    private static TreeItem<String> treeItem(УзелДерева x){TreeItem<String> t=new TreeItem<>(x.текст());for(var c:x.потомки())t.getChildren().add(treeItem(c));return t;}
    private static String treePath(TreeItem<?> item){if(item==null)return "-";ArrayDeque<String> path=new ArrayDeque<>();while(item.getParent()!=null){var parent=item.getParent();path.addFirst(Integer.toString(parent.getChildren().indexOf(item)));item=parent;}return String.join("/",path);}
    private void renderTable(Таблица p,TableView<List<String>> x){List<String> titles=x.getColumns().stream().map(TableColumn::getText).toList();if(!titles.equals(p.столбцы())){x.getColumns().clear();for(int i=0;i<p.количество_столбцов();i++){int col=i;TableColumn<List<String>,String> c=new TableColumn<>(p.столбцы().get(i));c.setSortable(false);c.setCellValueFactory(k->new ReadOnlyStringWrapper(k.getValue().get(col)));c.setCellFactory(TextFieldTableCell.forTableColumn());c.setOnEditCommit(k->event(()->p.изменить_ячейку(k.getTablePosition().getRow(),col,k.getNewValue())));x.getColumns().add(c);}}x.setEditable(p.редактируемая());if(!x.getItems().equals(p.строки()))x.getItems().setAll(p.строки());if(x.getSelectionModel().getSelectedIndex()!=p.индекс()){if(p.индекс()<0)x.getSelectionModel().clearSelection();else x.getSelectionModel().select(p.индекс());}}
}
