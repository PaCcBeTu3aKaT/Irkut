package иркут.совместимость.javafx;
import иркут.интерфейс.*;
import иркут.рантайм.IrkutMetadata;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.stage.Window;
import javafx.stage.Modality;
import java.util.Objects;
public final class ДиалогиJavaFX {
    private ДиалогиJavaFX(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static РезультатДиалога показать(Диалог model){return show(model,null);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static РезультатДиалога показать(Диалог model,ОкноJavaFX owner){return show(model,Objects.requireNonNull(owner).в_Stage());}
    private static РезультатДиалога show(Диалог model,Window owner){if(!Platform.isFxApplicationThread())throw new IllegalStateException("Требуется поток JavaFX");Objects.requireNonNull(model);if(model.вид()==ВидДиалога.ВВОД){TextInputDialog d=new TextInputDialog(model.начальное());setup(d,model,owner);var result=d.showAndWait();return new РезультатДиалога(result.isPresent(),result.orElse(""));}Alert d=new Alert(switch(model.вид()){case ОШИБКА->Alert.AlertType.ERROR;case ПОДТВЕРЖДЕНИЕ->Alert.AlertType.CONFIRMATION;default->Alert.AlertType.INFORMATION;});setup(d,model,owner);return new РезультатДиалога(d.showAndWait().filter(x->x==ButtonType.OK).isPresent(),"");}
    private static void setup(javafx.scene.control.Dialog<?> d,Диалог model,Window owner){if(owner!=null){d.initOwner(owner);d.initModality(Modality.WINDOW_MODAL);}d.setTitle(model.заголовок());d.setHeaderText(null);d.setContentText(model.сообщение());for(ButtonType b:d.getDialogPane().getButtonTypes()){var node=d.getDialogPane().lookupButton(b);if(node instanceof Button x)x.setText(b==ButtonType.CANCEL?"Отмена":"ОК");}}
}
