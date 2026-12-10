package com.greenloop.data

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.greenloop.domain.FeedPost

/**
 * Paging 3 source backed by repository feed posts (verified posts first, newest first).
 */
class FeedPagingSource(
    private val postsProvider: () -> List<FeedPost>
) : PagingSource<Int, FeedPost>() {

    override fun getRefreshKey(state: PagingState<Int, FeedPost>): Int? =
        state.anchorPosition?.let { pos ->
            state.closestPageToPosition(pos)?.prevKey?.plus(1)
                ?: state.closestPageToPosition(pos)?.nextKey?.minus(1)
        }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, FeedPost> {
        val page = params.key ?: 0
        val pageSize = params.loadSize
        val all = postsProvider()
        val fromIndex = (page * pageSize).coerceAtMost(all.size)
        val toIndex = (fromIndex + pageSize).coerceAtMost(all.size)
        val slice = all.subList(fromIndex, toIndex)
        return LoadResult.Page(
            data = slice,
            prevKey = if (page == 0) null else page - 1,
            nextKey = if (toIndex >= all.size) null else page + 1
        )
    }
}
