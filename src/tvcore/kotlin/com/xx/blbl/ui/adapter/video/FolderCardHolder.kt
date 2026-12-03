package com.xx.blbl.ui.adapter.video

import android.text.TextUtils
import android.view.View
import androidx.appcompat.widget.AppCompatImageView
import androidx.appcompat.widget.AppCompatTextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.recyclerview.widget.RecyclerView
import com.xx.blbl.AppController
import com.xx.blbl.R
import com.xx.blbl.model.favorite.FavoriteFolderModel
import com.xx.blbl.model.favorite.FolderDetailModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import org.koin.java.KoinJavaComponent

/**
 * Holder for one favorite folder card.
 *
 * <p>Direct port of the shipped {@code p138v5.c}. The card shows the folder
 * title, its item count and a 16:9 cover. When the folder carries no cover but
 * has items, the detail request fills the cover in and caches it under
 * {@code fav<id>} so the next visit paints immediately.</p>
 */
class FolderCardHolder(view: View, onItemClick: ItemClick) : RecyclerView.ViewHolder(view) {

    val imageView: AppCompatImageView = view.findViewById(R.id.imageView)

    val title: AppCompatTextView = view.findViewById(R.id.textView)

    val sub: AppCompatTextView = view.findViewById(R.id.text_sub)

    private val network: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    init {
        val click = view.findViewById<ConstraintLayout>(R.id.click_view)
        click.setOnClickListener { v -> onItemClick.onClick(v, bindingAdapterPosition) }
    }

    /** Shipped folder branch of {@code p031e5.f.onBindViewHolder} (mode 1). */
    fun bind(folder: FavoriteFolderModel) {
        title.text = folder.title
        sub.text = String.format("%d个内容", folder.media_count)
        if (!TextUtils.isEmpty(folder.imageUrl)) {
            VideoThumbnail.load(folder.imageUrl, imageView)
            return
        }
        if (folder.media_count <= 0) {
            return
        }
        network.value.getFavoriteDetail(
            folder.id,
            object : NetResultCallback<BaseResponse<FolderDetailModel>> {
                override fun onResponse(response: BaseResponse<FolderDetailModel>?) {
                    val detail = response?.data ?: return
                    AppController.accessor.get()
                        .getSharedPreferences("BLBL", 0)
                        .edit()
                        .putString("fav" + detail.id, detail.cover)
                        .apply()
                    VideoThumbnail.load(detail.cover, imageView)
                }

                override fun onFailure(throwable: Throwable?) {
                }
            },
        )
    }
}
