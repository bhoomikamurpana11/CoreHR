import test from 'node:test';
import assert from 'node:assert/strict';
import {buildHierarchy} from '../src/hierarchy.js';

test('builds multiple roots, multi-level reporting and siblings from database ids',()=>{
 const data=[{id:1,managerId:null},{id:2,managerId:1},{id:3,managerId:1},{id:4,managerId:2},{id:5,managerId:null}];
 const result=buildHierarchy(data);
 assert.deepEqual(result.roots.map(x=>x.id),[1,5]);
 assert.deepEqual(result.children.get(1).map(x=>x.id),[2,3]);
 assert.deepEqual(result.children.get(2).map(x=>x.id),[4]);
 assert.equal(result.children.has(4),false);
 assert.deepEqual(result.orphaned,[]);
});
test('detects self reporting and disconnected cycles without looping',()=>{
 const data=[{id:1,managerId:null},{id:2,managerId:3},{id:3,managerId:2},{id:4,managerId:4}];
 const result=buildHierarchy(data);
 assert.deepEqual(result.orphaned.map(x=>x.id),[2,3,4]);
});
test('changing manager changes the resulting tree',()=>{
 const data=[{id:1,managerId:null},{id:2,managerId:null},{id:3,managerId:1}];
 assert.deepEqual(buildHierarchy(data).children.get(1).map(x=>x.id),[3]);
 data[2].managerId=2;
 assert.deepEqual(buildHierarchy(data).children.get(2).map(x=>x.id),[3]);
});
