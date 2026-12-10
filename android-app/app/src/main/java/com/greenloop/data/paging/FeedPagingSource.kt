package com.greenloop.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.greenloop.data.model.PostDto
import com.greenloop.data.remote.GreenLoopApi

class FeedPagingSource(
    private val api: GreenLoopApi,
    private val verifiedOnly: Boolean,
) : PagingSource<Int, PostDto>() {

    override fun getRefreshKey(state: PagingState<Int, PostDto>): Int? {
        return state.anchorPosition?.let { anchor ->
            state.closestPageToPosition(anchor)?.prevKey?.plus(20)
                ?: state.closestPageToPosition(anchor)?.nextKey?.minus(20)
        }
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, PostDto> {
        val cursor = params.key ?: 0
        return try {
            val res = api.getFeed(cursor = cursor, limit = params.loadSize.coerceAtMost(50), verifiedOnly = verifiedOnly)
            LoadResult.Page(
                data = res.items,
                prevKey = if (cursor == 0) null else maxOf(0, cursor - params.loadSize),
                nextKey = res.next_cursor,
            )
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }
}
