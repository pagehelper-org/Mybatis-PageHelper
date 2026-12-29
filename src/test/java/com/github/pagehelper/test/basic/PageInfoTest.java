/*
 * The MIT License (MIT)
 *
 * Copyright (c) 2014-2023 abel533@gmail.com
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */

package com.github.pagehelper.test.basic;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.github.pagehelper.PageSerializable;
import com.github.pagehelper.mapper.UserMapper;
import com.github.pagehelper.model.User;
import com.github.pagehelper.util.MybatisHelper;
import org.apache.ibatis.session.SqlSession;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;

public class PageInfoTest {

    @Test
    public void testMappedPageInfoOnPartialLastPage() {
        try (SqlSession sqlSession = MybatisHelper.getSqlSession()) {
            UserMapper mapper = sqlSession.getMapper(UserMapper.class);
            Page<User> page = PageHelper.startPage(19, 10).doSelectPage(mapper::selectAll);
            PageInfo<Integer> ids = page.toPageInfo(User::getId);

            assertEquals(183, ids.getTotal());
            assertEquals(3, ids.getSize());
            assertEquals(page.get(0).getId(), ids.getList().get(0).intValue());
            assertEquals(181, ids.getStartRow());
            assertEquals(183, ids.getEndRow());
        }
    }

    @Test
    public void testMappedPageInfoOnEmptyPage() {
        try (SqlSession sqlSession = MybatisHelper.getSqlSession()) {
            UserMapper mapper = sqlSession.getMapper(UserMapper.class);
            Page<User> page = PageHelper.startPage(20, 10).doSelectPage(mapper::selectAll);
            PageInfo<Integer> ids = page.toPageInfo(User::getId);

            assertEquals(183, ids.getTotal());
            assertEquals(0, ids.getSize());
            assertEquals(0, ids.getStartRow());
            assertEquals(0, ids.getEndRow());
        }
    }

    /**
     * 使用Mapper接口调用时，使用PageHelper.startPage效果更好，不需要添加Mapper接口参数
     */
    @Test
    public void testPageSize10() {
        SqlSession sqlSession = MybatisHelper.getSqlSession();
        UserMapper userMapper = sqlSession.getMapper(UserMapper.class);
        try {
            //获取第1页，10条内容，默认查询总数count
            PageHelper.startPage(1, 10);
            List<User> list = userMapper.selectAll();
            System.out.println(list);
            PageInfo<User> page = new PageInfo<User>(list);
            assertEquals(1, page.getPageNum());
            assertEquals(10, page.getPageSize());
            assertEquals(1, page.getStartRow());
            assertEquals(10, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(19, page.getPages());
            assertEquals(true, page.isIsFirstPage());
            assertEquals(false, page.isIsLastPage());
            assertEquals(false, page.isHasPreviousPage());
            assertEquals(true, page.isHasNextPage());

            PageSerializable<User> serializable = PageSerializable.of(list);
            assertEquals(183, serializable.getTotal());


            //获取第2页，10条内容，默认查询总数count
            PageHelper.startPage(2, 10);
            list = userMapper.selectAll();
            page = new PageInfo<User>(list);
            assertEquals(2, page.getPageNum());
            assertEquals(10, page.getPageSize());
            assertEquals(11, page.getStartRow());
            assertEquals(20, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(19, page.getPages());
            assertEquals(false, page.isIsFirstPage());
            assertEquals(false, page.isIsLastPage());
            assertEquals(true, page.isHasPreviousPage());
            assertEquals(true, page.isHasNextPage());


            //获取第19页，10条内容，默认查询总数count
            PageHelper.startPage(19, 10);
            list = userMapper.selectAll();
            page = new PageInfo<User>(list);
            assertEquals(19, page.getPageNum());
            assertEquals(10, page.getPageSize());
            assertEquals(181, page.getStartRow());
            assertEquals(183, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(19, page.getPages());
            assertEquals(false, page.isIsFirstPage());
            assertEquals(true, page.isIsLastPage());
            assertEquals(true, page.isHasPreviousPage());
            assertEquals(false, page.isHasNextPage());

        } finally {
            sqlSession.close();
        }
    }


    /**
     * 使用Mapper接口调用时，使用PageHelper.startPage效果更好，不需要添加Mapper接口参数
     */
    @Test
    public void testPageSize50() {
        SqlSession sqlSession = MybatisHelper.getSqlSession();
        UserMapper userMapper = sqlSession.getMapper(UserMapper.class);
        try {
            //获取第1页，50条内容，默认查询总数count
            PageHelper.startPage(1, 50);
            List<User> list = userMapper.selectAll();
            PageInfo<User> page = new PageInfo<User>(list);
            assertEquals(1, page.getPageNum());
            assertEquals(50, page.getPageSize());
            assertEquals(1, page.getStartRow());
            assertEquals(50, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(4, page.getPages());
            assertEquals(true, page.isIsFirstPage());
            assertEquals(false, page.isIsLastPage());
            assertEquals(false, page.isHasPreviousPage());
            assertEquals(true, page.isHasNextPage());


            //获取第2页，50条内容，默认查询总数count
            PageHelper.startPage(2, 50);
            list = userMapper.selectAll();
            page = new PageInfo<User>(list);
            assertEquals(2, page.getPageNum());
            assertEquals(50, page.getPageSize());
            assertEquals(51, page.getStartRow());
            assertEquals(100, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(4, page.getPages());
            assertEquals(false, page.isIsFirstPage());
            assertEquals(false, page.isIsLastPage());
            assertEquals(true, page.isHasPreviousPage());
            assertEquals(true, page.isHasNextPage());

            //获取第3页，50条内容，默认查询总数count
            PageHelper.startPage(3, 50);
            list = userMapper.selectAll();
            page = new PageInfo<User>(list);
            assertEquals(3, page.getPageNum());
            assertEquals(50, page.getPageSize());
            assertEquals(101, page.getStartRow());
            assertEquals(150, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(4, page.getPages());
            assertEquals(false, page.isIsFirstPage());
            assertEquals(false, page.isIsLastPage());
            assertEquals(true, page.isHasPreviousPage());
            assertEquals(true, page.isHasNextPage());


            //获取第4页，50条内容，默认查询总数count
            PageHelper.startPage(4, 50);
            list = userMapper.selectAll();
            page = new PageInfo<User>(list);
            assertEquals(4, page.getPageNum());
            assertEquals(50, page.getPageSize());
            assertEquals(151, page.getStartRow());
            assertEquals(183, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(4, page.getPages());
            assertEquals(false, page.isIsFirstPage());
            assertEquals(true, page.isIsLastPage());
            assertEquals(true, page.isHasPreviousPage());
            assertEquals(false, page.isHasNextPage());

        } finally {
            sqlSession.close();
        }
    }


    /**
     * 使用Mapper接口调用时，使用PageHelper.startPage效果更好，不需要添加Mapper接口参数
     */
    @Test
    public void testNavigatePages() {
        SqlSession sqlSession = MybatisHelper.getSqlSession();
        UserMapper userMapper = sqlSession.getMapper(UserMapper.class);
        try {
            //获取第1页，10条内容，默认查询总数count
            PageHelper.startPage(1, 10);
            List<User> list = userMapper.selectAll();
            PageInfo<User> page = new PageInfo<User>(list, 20);
            assertEquals(1, page.getPageNum());
            assertEquals(10, page.getPageSize());
            assertEquals(1, page.getStartRow());
            assertEquals(10, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(19, page.getPages());
            assertEquals(true, page.isIsFirstPage());
            assertEquals(false, page.isIsLastPage());
            assertEquals(false, page.isHasPreviousPage());
            assertEquals(true, page.isHasNextPage());

            //获取第2页，50条内容，默认查询总数count
            PageHelper.startPage(2, 50);
            list = userMapper.selectAll();
            page = new PageInfo<User>(list, 2);
            assertEquals(2, page.getPageNum());
            assertEquals(50, page.getPageSize());
            assertEquals(51, page.getStartRow());
            assertEquals(100, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(4, page.getPages());
            assertEquals(false, page.isIsFirstPage());
            assertEquals(false, page.isIsLastPage());
            assertEquals(true, page.isHasPreviousPage());
            assertEquals(true, page.isHasNextPage());
        } finally {
            sqlSession.close();
        }
    }


    /**
     * 手动指定记录总数，返回分页信息
     */
    @Test
    public void testPageInfoOfTotal() {
        SqlSession sqlSession = MybatisHelper.getSqlSession();
        UserMapper userMapper = sqlSession.getMapper(UserMapper.class);
        try {
            //获取第1页，10条内容，关闭查询总数
            PageHelper.startPage(1, 10, false);
            List<User> list = userMapper.selectAll();
            System.out.println(list);

            //手动指定总数
            PageInfo<User> page = PageInfo.of(183L, list);

            assertEquals(1, page.getPageNum());
            assertEquals(10, page.getPageSize());
            assertEquals(1, page.getStartRow());
            assertEquals(10, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(19, page.getPages());
            assertEquals(true, page.isIsFirstPage());
            assertEquals(false, page.isIsLastPage());
            assertEquals(false, page.isHasPreviousPage());
            assertEquals(true, page.isHasNextPage());

            PageSerializable<User> serializable = PageSerializable.of(list);
            assertEquals(183, serializable.getTotal());


            //获取第2页，10条内容，关闭查询总数
            PageHelper.startPage(2, 10, false);
            list = userMapper.selectAll();

            //手动指定总数
            page = PageInfo.of(183L, list);

            assertEquals(2, page.getPageNum());
            assertEquals(10, page.getPageSize());
            assertEquals(11, page.getStartRow());
            assertEquals(20, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(19, page.getPages());
            assertEquals(false, page.isIsFirstPage());
            assertEquals(false, page.isIsLastPage());
            assertEquals(true, page.isHasPreviousPage());
            assertEquals(true, page.isHasNextPage());


            //获取第19页，10条内容，关闭查询总数
            PageHelper.startPage(19, 10, false);
            list = userMapper.selectAll();

            //手动指定总数
            page = PageInfo.of(183L, list);

            assertEquals(19, page.getPageNum());
            assertEquals(10, page.getPageSize());
            assertEquals(181, page.getStartRow());
            assertEquals(183, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(19, page.getPages());
            assertEquals(false, page.isIsFirstPage());
            assertEquals(true, page.isIsLastPage());
            assertEquals(true, page.isHasPreviousPage());
            assertEquals(false, page.isHasNextPage());


            //不使用PageHelper.startPage
            list = userMapper.selectAll();

            //手动指定总数
            page = PageInfo.of(183L, list);

            assertEquals(1, page.getPageNum());
            assertEquals(183, page.getPageSize());
            assertEquals(0, page.getStartRow());
            assertEquals(182, page.getEndRow());
            assertEquals(183, page.getTotal());
            assertEquals(1, page.getPages());
            assertEquals(true, page.isIsFirstPage());
            assertEquals(true, page.isIsLastPage());
            assertEquals(false, page.isHasPreviousPage());
            assertEquals(false, page.isHasNextPage());


        } finally {
            sqlSession.close();
        }
    }
}
