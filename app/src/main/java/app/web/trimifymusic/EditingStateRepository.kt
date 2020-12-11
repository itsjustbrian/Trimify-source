package app.web.trimifymusic

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EditingStateRepository @Inject constructor() {
    private val mutableIsEditing = MutableLiveData<Boolean>()
    val isEditing = mutableIsEditing.distinctUntilChanged()
    fun setEditingState(isEditing: Boolean) {
        mutableIsEditing.value = isEditing
    }
}